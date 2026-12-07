/* Interactive preview state & live score calculator for the Unscroll landing page. */
(() => {
  const DAYS = {
    dec2: {
      date: 'Wed, 2 Dec',
      score: 76,
      label: 'Balanced',
      color: '#15803d',
      total: '4h 26m',
      distracting: '47m / 2h',
      goalText: 'Within goal',
      unlocks: 0,
      cats: [
        { name: 'Other', time: '2h 16m', pct: 51, color: '#8a8f98' },
        { name: 'Chat', time: '47m', pct: 17, color: '#25d366' },
        { name: 'Productive', time: '35m', pct: 13, color: '#4da3ff' },
        { name: 'Social', time: '33m', pct: 12, color: '#e1306c', badge: true },
        { name: 'Video', time: '13m', pct: 4, color: '#ff5a5a', badge: true },
      ],
      hours: [34, 42, 78, 48, 22, 8, 36, 84, 6, 26, 8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0],
      apps: [
        { name: 'YouTube', cat: 'Video', time: '1h 21m', opens: '4 opens', pct: 84, color: '#ff5a5a' },
        { name: 'WhatsApp', cat: 'Chat', time: '47m', opens: '16 opens', pct: 52, color: '#25d366' },
        { name: 'Instagram', cat: 'Social', time: '33m', opens: '8 opens', pct: 36, color: '#e1306c' },
        { name: 'Reddit', cat: 'Social', time: '24m', opens: '5 opens', pct: 26, color: '#e1306c' },
      ],
    },
    dec1: {
      date: 'Tue, 1 Dec',
      score: 20,
      label: 'Heavy',
      color: '#dc2626',
      total: '10h 10m',
      distracting: '8h 38m / 2h',
      goalText: 'Over goal',
      unlocks: 74,
      cats: [
        { name: 'Video', time: '5h 12m', pct: 51, color: '#ff5a5a', badge: true },
        { name: 'Social', time: '3h 26m', pct: 34, color: '#e1306c', badge: true },
        { name: 'Chat', time: '58m', pct: 10, color: '#25d366' },
        { name: 'Other', time: '34m', pct: 5, color: '#8a8f98' },
      ],
      hours: [52, 0, 0, 0, 0, 0, 0, 0, 0, 8, 66, 70, 26, 62, 60, 56, 40, 8, 46, 62, 58, 66, 60, 44],
      apps: [
        { name: 'YouTube', cat: 'Video', time: '5h 12m', opens: '14 opens', pct: 95, color: '#ff5a5a' },
        { name: 'Instagram', cat: 'Social', time: '2h 18m', opens: '29 opens', pct: 54, color: '#e1306c' },
        { name: 'Reddit', cat: 'Social', time: '1h 08m', opens: '11 opens', pct: 28, color: '#e1306c' },
        { name: 'WhatsApp', cat: 'Chat', time: '58m', opens: '34 opens', pct: 22, color: '#25d366' },
      ],
    },
    nov29: {
      date: 'Sun, 29 Nov',
      score: 80,
      label: 'Balanced',
      color: '#15803d',
      total: '4h 08m',
      distracting: '1h 58m / 2h',
      goalText: 'Within goal',
      unlocks: 5,
      cats: [
        { name: 'Video', time: '1h 21m', pct: 33, color: '#ff5a5a', badge: true },
        { name: 'Social', time: '37m', pct: 15, color: '#e1306c', badge: true },
        { name: 'Chat', time: '44m', pct: 18, color: '#25d366' },
        { name: 'Productive', time: '52m', pct: 21, color: '#4da3ff' },
        { name: 'Other', time: '34m', pct: 13, color: '#8a8f98' },
      ],
      hours: [28, 36, 12, 0, 0, 0, 14, 24, 38, 42, 32, 18, 22, 26, 30, 18, 24, 34, 44, 36, 20, 10, 6, 0],
      apps: [
        { name: 'YouTube', cat: 'Video', time: '1h 21m', opens: '4 opens', pct: 76, color: '#ff5a5a' },
        { name: 'Flip Clock', cat: 'Productive', time: '52m', opens: '3 opens', pct: 50, color: '#4da3ff' },
        { name: 'WhatsApp', cat: 'Chat', time: '44m', opens: '12 opens', pct: 42, color: '#25d366' },
        { name: 'Instagram', cat: 'Social', time: '37m', opens: '7 opens', pct: 34, color: '#e1306c' },
      ],
    },
  };

  const renderHeroWindow = (dayKey) => {
    const d = DAYS[dayKey];
    if (!d) return;
    const scoreEl = document.querySelector('[data-hero-score]');
    const labelEl = document.querySelector('[data-hero-label]');
    const ringEl = document.querySelector('[data-hero-ring]');
    const totalEl = document.querySelector('[data-hero-total]');
    const distEl = document.querySelector('[data-hero-dist]');
    const goalEl = document.querySelector('[data-hero-goal]');
    const barEl = document.querySelector('[data-hero-bar]');
    if (!scoreEl || !ringEl) return;

    scoreEl.textContent = String(d.score);
    if (labelEl) {
      labelEl.textContent = d.label;
      labelEl.style.color = d.color;
    }
    const circ = 2 * Math.PI * 36;
    ringEl.setAttribute('stroke-dasharray', `${(d.score / 100) * circ} ${circ}`);
    ringEl.setAttribute('stroke', d.color);
    if (totalEl) totalEl.textContent = d.total;
    if (distEl) {
      distEl.textContent = d.distracting;
      distEl.style.color = d.color;
    }
    if (goalEl) {
      goalEl.textContent = d.goalText;
      goalEl.style.color = d.color;
    }
    if (barEl) {
      barEl.innerHTML = d.cats.map((c) => `<i style="flex:${c.pct};background:${c.color}"></i>`).join('');
    }
  };

  const renderExplorerDay = (dayKey) => {
    const d = DAYS[dayKey];
    if (!d) return;
    const dateEl = document.querySelector('[data-exp-date]');
    const scoreEl = document.querySelector('[data-exp-score]');
    const ringEl = document.querySelector('[data-exp-ring]');
    const statusEl = document.querySelector('[data-exp-status]');
    const totalEl = document.querySelector('[data-exp-total]');
    const distEl = document.querySelector('[data-exp-dist]');
    const unlocksEl = document.querySelector('[data-exp-unlocks]');
    const barEl = document.querySelector('[data-exp-bar]');
    const catsEl = document.querySelector('[data-exp-cats]');
    const hourlyEl = document.querySelector('[data-exp-hourly]');
    const appsEl = document.querySelector('[data-exp-apps]');

    if (dateEl) dateEl.textContent = d.date;
    if (scoreEl) scoreEl.textContent = String(d.score);
    if (statusEl) {
      statusEl.textContent = `${d.label} · ${d.goalText}`;
      statusEl.style.color = d.color;
    }
    if (ringEl) {
      const circ = 2 * Math.PI * 38;
      ringEl.setAttribute('stroke-dasharray', `${(d.score / 100) * circ} ${circ}`);
      ringEl.setAttribute('stroke', d.color);
    }
    if (totalEl) totalEl.textContent = d.total;
    if (distEl) {
      distEl.textContent = d.distracting;
      distEl.style.color = d.color;
    }
    if (unlocksEl) unlocksEl.textContent = String(d.unlocks);
    if (barEl) {
      barEl.innerHTML = d.cats.map((c) => `<i style="flex:${c.pct};background:${c.color}"></i>`).join('');
    }
    if (catsEl) {
      catsEl.innerHTML = d.cats
        .map(
          (c) => `<div class="exp-cat"><span><i style="background:${c.color}"></i>${c.name}${c.badge ? '<em class="exp-tag">Distracting</em>' : ''}</span><b>${c.time} · ${c.pct}%</b></div>`
        )
        .join('');
    }
    if (hourlyEl) {
      hourlyEl.innerHTML = d.hours
        .map((h, i) => {
          const late = i < 5 || i === 23;
          const color = late ? '#ef4444' : '#15803d';
          const height = Math.max(4, Math.round((h / 100) * 68));
          return `<span class="exp-hbar ${late ? 'is-late' : ''}" title="${i}:00"><i style="height:${h === 0 ? 3 : height}px;background:${h === 0 ? 'rgba(128,136,144,0.22)' : color}"></i></span>`;
        })
        .join('');
    }
    if (appsEl) {
      appsEl.innerHTML = d.apps
        .map(
          (a) => `<div class="exp-app"><div class="exp-app__top"><b>${a.name}</b><span>${a.time} · ${a.opens}</span></div><div class="exp-app__track"><i style="width:${a.pct}%;background:${a.color}"></i></div></div>`
        )
        .join('');
    }
  };

  const updateScoreCalc = () => {
    const dist = Number(document.getElementById('sim-dist')?.value ?? 130);
    const unlocks = Number(document.getElementById('sim-unlocks')?.value ?? 62);
    const night = Number(document.getElementById('sim-night')?.value ?? 20);
    const total = Number(document.getElementById('sim-total')?.value ?? 285);
    const goal = 120;

    const pGoal = Math.min(40, Math.floor(Math.max(0, dist - goal) / 3));
    const pUnlocks = Math.min(20, Math.floor(Math.max(0, unlocks - 50) / 3));
    const pNight = Math.min(20, Math.floor(Math.max(0, night) / 3));
    const pTotal = Math.min(20, Math.floor(Math.max(0, total - 240) / 6));
    const score = Math.max(0, 100 - pGoal - pUnlocks - pNight - pTotal);

    const fmt = (m) => (m >= 60 ? `${Math.floor(m / 60)}h ${m % 60}m` : `${m}m`);
    const setText = (id, v) => {
      const el = document.getElementById(id);
      if (el) el.textContent = v;
    };
    setText('sim-dist-val', fmt(dist));
    setText('sim-unlocks-val', `${unlocks}`);
    setText('sim-night-val', fmt(night));
    setText('sim-total-val', fmt(total));
    setText('sim-score', `${score} / 100`);
    setText('sim-p-goal', `−${pGoal} pts`);
    setText('sim-p-unlocks', `−${pUnlocks} pts`);
    setText('sim-p-night', `−${pNight} pts`);
    setText('sim-p-total', `−${pTotal} pts`);
  };

  document.addEventListener('DOMContentLoaded', () => {
    // Hero day selector inside window
    document.querySelectorAll('[data-hero-day]').forEach((btn) => {
      btn.addEventListener('click', () => {
        document.querySelectorAll('[data-hero-day]').forEach((b) => b.classList.toggle('is-on', b === btn));
        renderHeroWindow(btn.dataset.heroDay);
      });
    });

    // Hero light/dark theme chip
    document.querySelectorAll('[data-hero-theme]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const dark = btn.dataset.heroTheme === 'dark';
        document.querySelectorAll('[data-hero-theme]').forEach((b) => b.classList.toggle('is-on', b === btn));
        const win = document.querySelector('.hero__window .d-win');
        if (win) win.classList.toggle('is-light-mode', !dark);
      });
    });

    // Product Explorer days
    document.querySelectorAll('[data-exp-day]').forEach((row) => {
      row.addEventListener('click', () => {
        document.querySelectorAll('[data-exp-day]').forEach((r) => r.classList.toggle('is-selected', r === row));
        renderExplorerDay(row.dataset.expDay);
      });
    });

    // Product Explorer view tabs (Overview / Insights / Apps / Settings)
    document.querySelectorAll('[data-exp-tab]').forEach((btn) => {
      btn.addEventListener('click', () => {
        const target = btn.dataset.expTab;
        document.querySelectorAll('[data-exp-tab]').forEach((b) => {
          const on = b === btn;
          b.classList.toggle('is-active', on);
          b.setAttribute('aria-selected', String(on));
        });
        document.querySelectorAll('[data-exp-panel]').forEach((p) => {
          p.hidden = p.dataset.expPanel !== target;
        });
      });
    });

    // Product Explorer Settings Theme mode + Test report
    document.querySelectorAll('[data-app-theme]').forEach((btn) => {
      btn.addEventListener('click', () => {
        document.querySelectorAll('[data-app-theme]').forEach((b) => b.classList.toggle('is-on', b === btn));
        const frame = document.querySelector('#product .app');
        if (frame) frame.classList.toggle('is-dark-preview', btn.dataset.appTheme === 'dark');
      });
    });

    const testNotifBtn = document.querySelector('[data-test-report]');
    const notifToast = document.querySelector('[data-report-toast]');
    if (testNotifBtn && notifToast) {
      testNotifBtn.addEventListener('click', () => {
        notifToast.hidden = false;
      });
    }

    // Score formula interactive sliders
    let lastTick = 0;
    document.querySelectorAll('[data-sim-input]').forEach((input) => {
      input.addEventListener('input', () => {
        updateScoreCalc();
        const now = performance.now();
        if (now - lastTick > 75 && window.unscrollSfx) {
          window.unscrollSfx.tick();
          lastTick = now;
        }
      });
    });

    renderHeroWindow('dec2');
    renderExplorerDay('dec2');
    updateScoreCalc();
  });
})();
