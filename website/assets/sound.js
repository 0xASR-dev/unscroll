/* Web Audio UI sound synthesizer for interactive controls on Unscroll's site. */
(() => {
  let ctx = null;
  let muted = false;
  try {
    muted = localStorage.getItem('unscroll_sfx_muted') === '1';
  } catch (_) {}

  const ensureCtx = () => {
    if (muted) return null;
    const AC = window.AudioContext || window.webkitAudioContext;
    if (!AC) return null;
    if (!ctx) ctx = new AC();
    if (ctx.state === 'suspended') ctx.resume().catch(() => {});
    return ctx;
  };

  const playTone = (freqStart, freqEnd, duration, gainPeak, type = 'sine', delay = 0) => {
    const c = ensureCtx();
    if (!c) return;
    const t = c.currentTime + delay;
    const osc = c.createOscillator();
    const gain = c.createGain();
    osc.type = type;
    osc.frequency.setValueAtTime(freqStart, t);
    if (freqEnd !== freqStart) {
      osc.frequency.exponentialRampToValueAtTime(Math.max(40, freqEnd), t + duration);
    }
    gain.gain.setValueAtTime(0.0001, t);
    gain.gain.exponentialRampToValueAtTime(gainPeak, t + 0.004);
    gain.gain.exponentialRampToValueAtTime(0.0001, t + duration);
    osc.connect(gain);
    gain.connect(c.destination);
    osc.start(t);
    osc.stop(t + duration + 0.01);
  };

  const sfx = {
    click: () => playTone(540, 290, 0.036, 0.075, 'triangle'),
    tick: () => playTone(880, 620, 0.018, 0.038, 'sine'),
    switchOn: () => {
      playTone(580, 740, 0.035, 0.06, 'sine', 0);
      playTone(880, 980, 0.045, 0.055, 'sine', 0.025);
    },
    switchOff: () => {
      playTone(720, 520, 0.04, 0.05, 'sine', 0);
      playTone(460, 340, 0.045, 0.045, 'sine', 0.025);
    },
    chime: () => {
      [523.25, 659.25, 783.99, 987.77].forEach((f, i) => {
        playTone(f, f * 1.002, 0.24, 0.045, 'sine', i * 0.055);
      });
    },
  };

  const syncButtons = () => {
    document.querySelectorAll('[data-sound-toggle]').forEach((btn) => {
      btn.setAttribute('aria-pressed', String(!muted));
      btn.setAttribute('aria-label', muted ? 'Enable UI sound effects' : 'Mute UI sound effects');
      const label = btn.querySelector('[data-sound-label]');
      if (label) label.textContent = muted ? 'Sound off' : 'Sound on';
    });
  };

  document.addEventListener('DOMContentLoaded', () => {
    syncButtons();
    document.addEventListener('click', (e) => {
      const toggle = e.target.closest('[data-sound-toggle]');
      if (toggle) {
        muted = !muted;
        try {
          localStorage.setItem('unscroll_sfx_muted', muted ? '1' : '0');
        } catch (_) {}
        syncButtons();
        if (!muted) sfx.switchOn();
        return;
      }
      const btn = e.target.closest('.btn, .tab, .ui-switch, [data-sfx]');
      if (!btn) return;
      const kind = btn.dataset.sfx;
      if (kind === 'chime') sfx.chime();
      else if (kind === 'tick') sfx.tick();
      else if (btn.classList.contains('ui-switch')) {
        btn.classList.contains('is-on') ? sfx.switchOn() : sfx.switchOff();
      } else {
        sfx.click();
      }
    });
  });

  window.unscrollSfx = sfx;
})();
