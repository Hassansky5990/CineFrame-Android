package com.cineframe.app.data

/**
 * Injected into embedded player pages by both the player and the server lab.
 * Playback only counts after decoded frames and the playhead both advance, so
 * a loaded page, a trailer or a seek cannot pass as a working server.
 */
internal const val PLAYBACK_PROBE_JS = """
(function(){
  if (window.__cfProbe) return; window.__cfProbe = true;
  var last = -1, savedAt = 0, started = false, sampled = null;
  var installedAt = performance.now();

  function findVideo() {
    var video = document.querySelector('video');
    if (video) return video;
    var frames = document.querySelectorAll('iframe');
    for (var i = 0; i < frames.length; i++) {
      var doc = frames[i].contentDocument;
      var nested = doc && doc.querySelector('video');
      if (nested) return nested;
    }
    return null;
  }

  // Verify that decoded frames and the playhead both advance, not just metadata or a seek.
  function checkStartup(v, now) {
    if (started || now - installedAt > 45000) return;
    if (!v || v.paused || v.seeking || v.readyState < 2 || v.videoWidth <= 0 ||
        v.clientWidth <= 0 || v.clientHeight <= 0 || !Number.isFinite(v.duration) || v.duration < 300) {
      sampled = null;
      return;
    }
    var quality = v.getVideoPlaybackQuality && v.getVideoPlaybackQuality();
    var frames = quality ? quality.totalVideoFrames - quality.droppedVideoFrames : v.webkitDecodedFrameCount;
    if (!(frames > 0)) return;
    if (!sampled || sampled.video !== v || now - sampled.at > 4000 || v.currentTime < sampled.position) {
      sampled = {video: v, position: v.currentTime, frames: frames, at: now};
      return;
    }
    var elapsed = now - sampled.at;
    var advanced = v.currentTime - sampled.position;
    var expected = elapsed / 1000 * v.playbackRate;
    if (advanced > expected + .35 || advanced < expected - .65) {
      sampled = null;
    } else if (advanced >= 2 && frames > sampled.frames) {
      started = true;
      CFBridge.started(Math.round(elapsed));
    }
  }

  function tick() {
    try {
      var v = findVideo(), now = performance.now();
      checkStartup(v, now);
      if (v && now - savedAt >= 4000 && v.currentTime > 0 && Math.abs(v.currentTime - last) > 3) {
        last = v.currentTime;
        savedAt = now;
        CFBridge.post(Math.floor(v.currentTime), Math.floor(v.duration || 0));
      }
      if (v && v.readyState >= 2 && !v.__cfAlive) {
        v.__cfAlive = true;
        try { CFBridge.alive(); } catch(e){}
      }
      if (v && !v.__cfTagged) {
        v.__cfTagged = true;
        v.addEventListener('ended', function(){ try { CFBridge.ended(); } catch(e){} });
      }
    } catch(e){}
    var age = performance.now() - installedAt;
    setTimeout(tick, started || age > 45000 ? 4000 : age > 12000 ? 1000 : 200);
  }
  tick();
})();
"""
