"""Measure visible playback in a clean Chrome session. Uses only Python's standard library."""
import argparse
from contextlib import contextmanager, suppress
from datetime import datetime, timezone
from functools import partial
from hashlib import sha256
from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
import json
import os
from pathlib import Path
import shutil
import socket
import statistics
import subprocess
import tempfile
import threading
import time
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urlsplit
from urllib.request import ProxyHandler, Request, build_opener, urlopen


# A plausible full-title runtime prevents a trailer or pre-roll from qualifying.
CASES = {
    'film': ('movie', 157336, 'Interstellar', 9600, 10560),
    'film-second': ('movie', 27205, 'Inception', 8550, 9300),
    'series': ('tv', 1396, 'Breaking Bad', 2880, 3840),
    'series-second': ('tv', 60059, 'Better Call Saul', 2880, 3660),
    'anime-series': ('tv', 1429, 'Attack on Titan', 1200, 1680),
    'anime-series-second': ('tv', 95479, 'Jujutsu Kaisen', 1200, 1680),
    'anime-film': ('movie', 129, 'Spirited Away', 7080, 7920),
    'anime-film-second': ('movie', 128, 'Princess Mononoke', 7700, 8500),
}
GROUPS = ('film', 'series', 'anime-series', 'anime-film')
# The exact 25 routes offered by the app after the provider expansion.
BROWSER_POOL = (
    'vidzee', 'vixsrc', 'vidlink', 'vidnest', 'vidsrcto',
    'vidsrcsu', 'embedheaven', '2embedcc', 'vidrift', 'cinesrc',
    'autoembed', 'nontongo', 'aniflow', 'vidlux', 'vidora',
    'embedwave', 'primesrc', 'vsembed', 'videasy-ws', 'vidsrcsh',
    'stellar', 'vidy', 'shuttletv', 'streamimdb', 'flixer',
)
FAST_SECONDS = 5.0
CONTROL = 'https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4'
CONTROL_SHA256 = '0cd83d944a6ca7822b4a8306cecc60a36e859b041f6702c6a1ad9ead78924451'


def candidates(case):
    kind, mid, _, _, _ = CASES[case]
    tv = kind == 'tv'
    path = f'{kind}/{mid}' + ('/1/1' if tv else '')
    hyphenated = f'{mid}-1-1' if tv else str(mid)
    episode = '&season=1&episode=1' if tv else ''
    audio = quote('audio="japanese"' if case.startswith('anime-') else 'audio="english"', safe='=')
    return {
        'vidzee': f'https://player.vidzee.wtf/embed/{path}',
        'vixsrc': f'https://vixsrc.to/{path}',
        'vidlink': 'https://vidlink.pro/' + path + '?autoplay=true',
        'vidnest': 'https://vidnest.fun/' + path,
        'vidsrcto': 'https://vidsrc.to/embed/' + path,
        'vidsrcsu': 'https://vidsrc.su/embed/' + path,
        'embedheaven': 'https://player.embedheaven.st/' + path + '?autoplay=1&showServersTab=0',
        '2embedcc': f'https://www.2embed.cc/embedtv/{mid}&s=1&e=1' if tv else f'https://www.2embed.cc/embed/{mid}',
        'vidrift': 'https://embed.vidrift.net/embed/' + path,
        'cinesrc': f'https://cinesrc.st/embed/{kind}/{mid}' + ('?s=1&e=1&autonext=false' if tv else ''),
        'autoembed': f'https://autoembed.me/{kind}/tmdb/{hyphenated}?autoplay=1',
        'nontongo': 'https://www.nontongo.win/embed/' + path,
        'aniflow': f'https://api.aniflow.cc/embed/{path}/{audio}',
        'vidlux': 'https://vidlux.xyz/embed/' + path + '?autoplay=true',
        'vidora': 'https://vidora.ac/' + path + '?autoplay=true',
        'embedwave': 'https://embedwave.cc/embed/' + path,
        'primesrc': f'https://primesrc.me/embed/{kind}?tmdb={mid}' + episode,
        'vsembed': 'https://vsembed.ru/embed/' + path,
        'videasy-ws': 'https://player.videasy.ws/embed/' + path,
        'vidsrcsh': 'https://vidsrc.sh/embed/' + path + '?autoplay=1',
        'stellar': f'https://stellar.rip/en/watch/embed/{kind}/{hyphenated}',
        'vidy': 'https://vidy.st/' + path + '?autoplay=true',
        'shuttletv': f'https://shuttletv.pk/watch/{mid}' + ('?s=1&e=1' if tv else ''),
        'streamimdb': 'https://streamimdb.ru/embed/' + path,
        'flixer': 'https://flixer.gd/watch/' + path,
    }


# Only user-facing controls and HTMLMediaElement playback measurements. No media URLs are read.
OBSERVE = r'''
const visible = e => {const r=e.getBoundingClientRect(), s=getComputedStyle(e);
 return r.width>12&&r.height>12&&r.right>0&&r.bottom>0&&r.left<innerWidth&&r.top<innerHeight&&s.visibility!=='hidden'&&s.display!=='none'&&Number(s.opacity)>0;};
const body=(document.body?.innerText||'').slice(0,700).toLowerCase();
const blocked=/verify you are human|verify you are not a robot|checking your browser|access denied|unavailable for legal reasons|not available in your (country|region)|enable javascript and cookies to continue/.test(body)||/just a moment|attention required/i.test(document.title);
const unavailable=/video (is )?not found|no (valid )?sources (found|available)|episode not found|content not found|domain is for sale/.test(body);
const errorPage=location.protocol==='chrome-error:' || (document.documentURI||'').startsWith('chrome-error:');
const frames=Array.from(document.querySelectorAll('iframe')).filter(e=>visible(e)&&e.clientWidth>120&&e.clientHeight>70&&!/advert|sponsor|banner/i.test(e.title+' '+e.name)).sort((a,b)=>b.clientHeight*b.clientWidth-a.clientHeight*a.clientWidth).slice(0,2);
const vs=Array.from(document.querySelectorAll('video')).filter(visible);
const videos=vs.map(v=>{const q=v.getVideoPlaybackQuality?.();return {t:v.currentTime,d:Number.isFinite(v.duration)?v.duration:0,w:v.videoWidth,h:v.videoHeight,paused:v.paused,ready:v.readyState,frames:q?Math.max(0,q.totalVideoFrames-q.droppedVideoFrames):v.webkitDecodedFrameCount||0,error:v.error?.code||0};});
const playControl='.vjs-big-play-button,.jw-icon-display,.playbtnx,#player_play,.plyr__control--overlaid';
const button=Array.from(document.querySelectorAll('button,[role=button],[aria-label],[title],#play-button,#playButton,.play-button,'+playControl)).find(e=>{
 if(!visible(e)||e.closest('a[href]')||e.disabled)return false;
 const r=e.getBoundingClientRect(),hit=document.elementFromPoint(r.left+r.width/2,r.top+r.height/2);
 if(!hit||!e.contains(hit))return false;
 const txt=[e.getAttribute('aria-label'),e.getAttribute('title'),e.textContent,e.id].filter(Boolean).map(s=>s.trim().toLowerCase());
 return txt.some(s=>/^(play|play video|play movie|play episode|play now|tap to play|click to play|start watching|watch now|play-button|playbutton|play_arrow|play_circle)$/.test(s))||e.matches(playControl);});
return {origin:location.origin,doc:performance.timeOrigin,errorPage,blocked,unavailable,videos,frames,button:button||(vs.find(v=>v.controls&&v.paused&&v.readyState>=2&&v.currentTime===0)||null)};
'''
ELEMENT = 'element-6066-11e4-a52e-4f735466cecf'


class Browser:
    def __init__(self, port):
        self.base = f'http://127.0.0.1:{port}'
        self.http = build_opener(ProxyHandler({}))
        self.prefix = ''
        self.version = ''

    def call(self, method, path, data=None, timeout=6):
        req = Request(self.base + self.prefix + path, data=json.dumps(data).encode() if data is not None else None,
                      headers={'Content-Type':'application/json'}, method=method)
        try:
            with self.http.open(req, timeout=timeout) as res: return json.load(res)['value']
        except HTTPError as exc:
            err = json.load(exc).get('value', {})
            raise RuntimeError(err.get('error', str(exc.code))) from exc

    @contextmanager
    def session(self):
        caps={'browserName':'chrome','pageLoadStrategy':'none','acceptInsecureCerts':False,
              'goog:chromeOptions':{'binary':shutil.which('google-chrome'), 'args':[
                  '--headless=new','--incognito','--window-size=800,600','--mute-audio',
                  '--autoplay-policy=no-user-gesture-required','--no-first-run']}}
        result=self.call('POST','/session',{'capabilities':{'alwaysMatch':caps}},timeout=25)
        self.prefix='/session/'+result['sessionId']; self.version=result['capabilities']['browserVersion']
        try: yield
        finally:
            with suppress(Exception): self.call('DELETE','')
            self.prefix=''

    def sample(self, url, minimum, maximum):
        host = urlsplit(url).hostname
        allowed = {host, host.removeprefix('www.'), 'www.' + host.removeprefix('www.')}
        started=time.monotonic(); first=None; clicked=set(); observations=set(); initial=None
        def result(status):
            return {'status':status,'startup_ms':None if first is None else round((first-started)*1000),
                    'play_taps':len(clicked),'observations':sorted(observations)}
        self.call('POST','/url',{'url':url})

        def walk(depth=0):
            nonlocal first,initial
            snap=self.call('POST','/execute/sync',{'script':OBSERVE,'args':[]})
            if snap['errorPage']: return 'browser-error'
            if snap['blocked']: return 'blocked'
            if not depth and snap['origin']!='null' and urlsplit(snap['origin']).hostname not in allowed:
                return 'redirected-away'
            if snap['unavailable']: observations.add('unavailable-message')
            now=time.monotonic()
            for i,v in enumerate(snap['videos']):
                observations.add('video-element')
                if v['error']:observations.add('media-error')
                if v['d'] and not minimum<=v['d']<=maximum:observations.add('other-runtime')
                if not(minimum<=v['d']<=maximum and v['w'] and v['h'] and v['frames']>0 and v['ready']>=2 and not v['paused'] and v['t']>0): continue
                identity=(snap['doc'],depth,i,round(v['d']))
                if first is None:
                    first=now; initial=(identity,v['t'],v['frames']); continue
                if identity!=initial[0]: continue
                elapsed=now-first; advanced=v['t']-initial[1]
                if 3<=advanced<=elapsed+.7 and elapsed<=4.4 and v['frames']>initial[2]:
                    return 'fast' if first-started<=FAST_SECONDS else 'slow'
            if first is None and snap['button'] and snap['doc'] not in clicked and len(clicked)<2:
                clicked.add(snap['doc'])
                try:self.call('POST','/element/'+snap['button'][ELEMENT]+'/click',{})
                except RuntimeError:observations.add('play-not-clickable')
            if depth<3:
                for frame in snap['frames']:
                    self.call('POST','/frame',{'id':frame})
                    try:
                        status=walk(depth+1)
                        if status:return status
                    finally:self.call('POST','/frame/parent',{})
            return None

        while time.monotonic() < (started+10 if first is None else first+4.5):
            if len(self.call('GET','/window/handles'))>1:return result('popup')
            try:
                self.call('POST','/frame',{'id':None});status=walk()
                if status:
                    if len(self.call('GET','/window/handles'))>1:return result('popup')
                    return result(status)
            except RuntimeError as exc:
                if str(exc) not in ('stale element reference','no such frame','no such element','javascript error','detached shadow root'):raise
            time.sleep(.15)
        return result('stalled' if first is not None else 'no-playback')


def main():
    parser=argparse.ArgumentParser();parser.add_argument('group',choices=GROUPS);parser.add_argument('output',type=Path);args=parser.parse_args()
    if len(BROWSER_POOL) != 25 or len(set(BROWSER_POOL)) != 25:
        raise RuntimeError('Playback matrix must contain 25 distinct providers')
    cases={case:CASES[case] for case in (args.group,args.group+'-second')}
    report={'date':datetime.now(timezone.utc).isoformat(),'group':args.group,'fast_limit_seconds':FAST_SECONDS,'cases':cases,'trials':[]}
    with tempfile.TemporaryDirectory() as directory, socket.socket() as sock:
        root=Path(directory);sock.bind(('127.0.0.1',0));port=sock.getsockname()[1];sock.close()
        class Quiet(SimpleHTTPRequestHandler):
            def log_message(self,*args):pass
        with urlopen(CONTROL,timeout=20) as res: clip=res.read(2_000_000)
        if sha256(clip).hexdigest()!=CONTROL_SHA256: raise RuntimeError('Unexpected positive-control file')
        (root/'clip.mp4').write_bytes(clip)
        (root/'index.html').write_text('<video width="640" muted autoplay playsinline controls src="clip.mp4"></video>')
        with ThreadingHTTPServer(('127.0.0.1',0),partial(Quiet,directory=directory)) as server, \
             subprocess.Popen(['chromedriver',f'--port={port}','--allowed-ips=127.0.0.1'],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL) as proc:
            threading.Thread(target=server.serve_forever,daemon=True).start(); b=Browser(port)
            try:
                for _ in range(50):
                    try:
                        if b.call('GET','/status')['ready']:break
                    except (URLError,TimeoutError): pass
                    time.sleep(.1)
                with b.session():report['control']=b.sample(f'http://127.0.0.1:{server.server_port}/index.html',4,6)
                report['chrome']=b.version
                if report['control']['status']!='fast':raise RuntimeError('H.264 playback control failed: '+str(report['control']))
                print('H.264 control:',report['control'],flush=True)
                names = BROWSER_POOL
                contenders = set(names)
                for repeat in (1,2):
                    # Confirm only providers that started both titles fast on the first pass.
                    for case,(_kind,_id,_title,minimum,maximum) in cases.items():
                        urls = candidates(case)
                        for name in names:
                            if repeat==2 and name not in contenders:continue
                            try:
                                with b.session():row=b.sample(urls[name],minimum,maximum)
                            except (RuntimeError,TimeoutError,URLError) as exc:
                                row={'status':'unverified','reason':type(exc).__name__,'startup_ms':None}
                            report['trials'].append(dict(provider=name,case=case,repeat=repeat,**row));print(name,case,repeat,row,flush=True)
                            args.output.write_text(json.dumps(report,indent=2))
                    contenders={n for n in contenders if all(r['status']=='fast' for r in report['trials'] if r['provider']==n)}
                ranked=sorted(contenders,key=lambda n:statistics.median(r['startup_ms'] for r in report['trials'] if r['provider']==n))
                report['qualified']=ranked
                best_six = {}
                for sample in cases:
                    leaders = []
                    for name in names:
                        trials = [t for t in report['trials'] if t['provider'] == name and t['case'] == sample and t['repeat'] == 1]
                        if len(trials) == 1 and trials[0]['status'] == 'fast' and trials[0].get('startup_ms', FAST_SECONDS * 1000 + 1) <= FAST_SECONDS * 1000:
                            leaders.append((name, trials[0]['startup_ms']))
                    best_six[sample] = [name for name, _ in sorted(leaders, key=lambda pair: pair[1])[:6]]
                report['best_six_per_sample'] = best_six
                args.output.write_text(json.dumps(report,indent=2))
                verdict=', '.join(ranked) if ranked else 'None qualified'
                print('Qualified:',verdict)
                if 'GITHUB_STEP_SUMMARY' in os.environ:
                    with open(os.environ['GITHUB_STEP_SUMMARY'],'a') as f:
                        print('## Playback timing: '+args.group+'\n\nQualified: **'+verdict+'**\n\nProvider | '+ ' | '.join(v[2] for v in cases.values())+'\n---|---|---',file=f)
                        for name in names:
                            cells=[r['status']+(f" ({r['startup_ms']} ms)" if r['startup_ms'] is not None else '') for r in report['trials'] if r['provider']==name and r['repeat']==1]
                            print(name+' | '+' | '.join(cells),file=f)
            finally:server.shutdown();proc.terminate()


if __name__=='__main__':main()
