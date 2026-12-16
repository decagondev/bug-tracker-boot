/*
 * Bugzooky modernization docs site.
 * Loads ../PRD.md, ../devlog.md, ../bugs-and-mitigations.md and ../README.md at runtime,
 * parses the conventions documented in docs/README.md, and renders dashboards plus full documents.
 */
(function () {
  'use strict';

  var md = window.Markdown;
  var SOURCES = {
    prd: '../PRD.md',
    devlog: '../devlog.md',
    bugs: '../bugs-and-mitigations.md',
    guide: '../README.md',
    parity: '../parity-matrix.md',
    strategy: '../quality-strategy.md',
    gallery: '../gallery.md',
    design: '../design.md',
    scorecards: '../parity/scorecards.md'
  };
  var LAYERS = ['Smoke', 'Golden', 'HTML', 'API', 'SPA'];

  /** Where the code, its issues and its board live (since the W6.S4 move to GitHub). */
  var REPO = {
    code: 'https://github.com/decagondev/bug-tracker-boot',
    issues: 'https://github.com/decagondev/bug-tracker-boot/issues',
    board: 'https://github.com/users/decagondev/projects/14'
  };
  var docs = {};
  var model = {};
  var main = document.getElementById('main');

  // ---------- helpers ----------

  function el(html) { var d = document.createElement('div'); d.innerHTML = html; return d; }
  function esc(s) { return md.esc(s); }

  function statusKey(text) {
    var t = String(text || '').toLowerCase();
    if (/done|fixed|accepted/.test(t)) return 'done';
    if (/progress|mitigated/.test(t)) return 'wip';
    if (/blocked|open/.test(t)) return 'open';
    if (/deferred|won.t fix|reverted/.test(t)) return 'parked';
    return 'planned';
  }

  /** Lines of a document with fenced code blocks blanked out, so templates are never parsed as data. */
  function codeFreeLines(src) {
    var inFence = false;
    return src.replace(/\r/g, '').split('\n').map(function (l) {
      if (/^\s*```/.test(l)) { inFence = !inFence; return ''; }
      return inFence ? '' : l;
    });
  }

  /** Parses "- **Key:** value" bullet fields (with indented continuation lines). */
  function parseFields(lines) {
    var fields = [];
    var cur = null;
    lines.forEach(function (l) {
      var m = l.match(/^- \*\*(.+?):\*\*\s?(.*)$/);
      if (m) { cur = { key: m[1], value: m[2] }; fields.push(cur); }
      else if (cur && /^\s{2,}\S/.test(l)) { cur.value += '\n' + l.replace(/^\s{2}/, ''); }
    });
    return fields;
  }

  function field(fields, key) {
    for (var i = 0; i < fields.length; i++) if (fields[i].key.toLowerCase() === key.toLowerCase()) return fields[i].value;
    return '';
  }

  /** Splits a document into "### " entries inside the given "## " sections. */
  function entries(src, sectionPattern) {
    var lines = codeFreeLines(src);
    var out = [];
    var section = null;
    var cur = null;
    lines.forEach(function (l) {
      var h2 = l.match(/^## (.+)$/);
      if (h2) { section = sectionPattern.test(h2[1]) ? h2[1].trim() : null; cur = null; return; }
      if (!section) return;
      var h3 = l.match(/^### (.+)$/);
      if (h3) { cur = { heading: h3[1].trim(), section: section, lines: [] }; out.push(cur); return; }
      if (cur) cur.lines.push(l);
    });
    out.forEach(function (e) { e.fields = parseFields(e.lines); });
    return out;
  }

  // ---------- parsing ----------

  function parsePlan(src) {
    var waves = [];
    var cur = null;
    codeFreeLines(src).forEach(function (l) {
      var w = l.match(/^### Wave (\d+) — (.+)$/);
      if (w) { cur = { n: +w[1], title: w[2].trim(), exit: '', slices: [] }; waves.push(cur); return; }
      if (/^#{1,3} /.test(l)) { cur = null; return; }
      if (!cur) return;
      var ex = l.match(/^\*Exit criteria:\*\s*(.*)$/);
      if (ex) { cur.exit = ex[1]; return; }
      var r = l.match(/^\|\s*(W\d+\.S\d+)\s*\|\s*(.+?)\s*\|\s*(.+?)\s*\|\s*(.+?)\s*\|\s*$/);
      if (r) cur.slices.push({ id: r[1], title: r[2], ref: r[3], status: r[4], key: statusKey(r[4]) });
    });
    waves.forEach(function (w) {
      w.done = w.slices.filter(function (s) { return s.key === 'done'; }).length;
      w.wip = w.slices.filter(function (s) { return s.key === 'wip'; }).length;
      w.total = w.slices.length;
      w.pct = w.total ? Math.round((w.done / w.total) * 100) : 0;
      w.state = w.total && w.done === w.total ? 'done' : (w.done || w.wip ? 'wip' : 'planned');
    });
    return waves;
  }

  function parseDevlog(src) {
    return entries(src, /^Entries$/i).map(function (e) {
      var m = e.heading.match(/^(\d{4}-\d{2}-\d{2})\s+—\s+(.+)$/);
      return {
        date: m ? m[1] : '',
        title: m ? m[2] : e.heading,
        fields: e.fields,
        slice: field(e.fields, 'Wave / slice'),
        status: field(e.fields, 'Status'),
        text: e.heading + '\n' + e.lines.join('\n')
      };
    });
  }

  // Image paths in gallery.md are relative to docs/ ("gallery/x.jpg"). The dev site lives in
  // docs/site/, so it needs "../"; a deployed build (content.js) has gallery/ beside index.html.
  function imageUrl(path) {
    return (window.BZ_DOCS ? '' : '../') + path.replace(/^\.?\//, '');
  }

  function parseGallery(src) {
    return entries(src, /^Shots$/i).map(function (e) {
      var sliceText = field(e.fields, 'Slice');
      var sm = sliceText.match(/W(\d+)\.S\d+/);
      return {
        title: e.heading,
        slice: sm ? sm[0] : '',
        wave: sm ? +sm[1] : null,
        date: field(e.fields, 'Date'),
        image: field(e.fields, 'Image').replace(/`/g, '').trim(),
        version: field(e.fields, 'App version'),
        shows: field(e.fields, 'Shows'),
        text: e.heading + '\n' + e.lines.join('\n')
      };
    }).filter(function (s) { return s.image; });
  }

  function shotFigure(s, small) {
    return '<figure class="shot' + (small ? ' small' : '') + '">' +
      '<button class="shot-open" data-full="' + esc(imageUrl(s.image)) + '" data-caption="' + esc(s.title) + '" ' +
      'aria-label="Open screenshot: ' + esc(s.title) + '">' +
      '<img src="' + esc(imageUrl(s.image)) + '" alt="' + esc(s.title) + '" loading="lazy"></button>' +
      '<figcaption><strong>' + esc(s.title) + '</strong>' +
      (small ? '' : '<span class="shot-meta">' + (s.slice ? md.inline(s.slice) + ' · ' : '') + esc(s.date) + '</span>' +
        (s.shows ? '<span class="shot-shows">' + md.inline(s.shows) + '</span>' : '') +
        (s.version ? '<span class="shot-meta">App: ' + md.inline(s.version) + '</span>' : '')) +
      '</figcaption></figure>';
  }

  /** Clicking a screenshot opens it full size; Escape, a click or the button closes it. */
  function wireLightbox(root) {
    root.querySelectorAll('.shot-open').forEach(function (btn) {
      btn.addEventListener('click', function () {
        var box = document.createElement('div');
        box.className = 'lightbox';
        box.setAttribute('role', 'dialog');
        box.setAttribute('aria-modal', 'true');
        box.setAttribute('aria-label', btn.getAttribute('data-caption'));
        box.innerHTML = '<figure><img src="' + esc(btn.getAttribute('data-full')) + '" alt="' + esc(btn.getAttribute('data-caption')) + '">' +
          '<figcaption>' + esc(btn.getAttribute('data-caption')) + '</figcaption></figure>' +
          '<button class="icon-btn lightbox-close" aria-label="Close">✕</button>';
        function close() { box.remove(); document.removeEventListener('keydown', onKey); btn.focus(); }
        function onKey(ev) { if (ev.key === 'Escape') close(); }
        box.addEventListener('click', close);
        document.addEventListener('keydown', onKey);
        document.body.appendChild(box);
        box.querySelector('.lightbox-close').focus();
      });
    });
  }

  function parseBugs(src) {
    return entries(src, /^(Bugs|Environment|Legacy risks)$/i).map(function (e) {
      var m = e.heading.match(/^((BUG|ENV|RISK)-\d{3})\s+—\s+(.+)$/);
      return {
        id: m ? m[1] : e.heading,
        type: m ? m[2] : 'BUG',
        title: m ? m[3] : e.heading,
        section: e.section,
        fields: e.fields,
        status: field(e.fields, 'Status'),
        severity: field(e.fields, 'Severity'),
        found: field(e.fields, 'Found'),
        text: e.heading + '\n' + e.lines.join('\n')
      };
    });
  }

  function cells(line) {
    return line.trim().replace(/^\|/, '').replace(/\|$/, '').split('|').map(function (c) { return c.trim(); });
  }

  /** Coverage cell: ✅ covered · ⬜ planned · ➖ not applicable. Smoke cells hold a check number (S3). */
  function coverageKey(text) {
    if (/✅/.test(text)) return 'done';
    if (/➖/.test(text)) return 'na';
    if (/^S\d+$/.test(text)) return 'planned';
    return 'planned';
  }

  function parseParity(src) {
    var behaviours = [];
    var deviations = [];
    var group = '';
    codeFreeLines(src).forEach(function (l) {
      var h = l.match(/^### (.+)$/);
      if (h) { group = h[1].trim(); return; }
      if (/^\|\s*BHV-\d{3}\s*\|/.test(l)) {
        var c = cells(l);
        var cov = {};
        LAYERS.forEach(function (layer, i) { cov[layer] = { text: c[4 + i] || '', key: coverageKey(c[4 + i] || '') }; });
        behaviours.push({ id: c[0], group: group, area: c[1], behaviour: c[2], policy: c[3], cov: cov });
      } else if (/^\|\s*DEV-\d{3}\s*\|/.test(l)) {
        var d = cells(l);
        deviations.push({ id: d[0], behaviours: d[1], change: d[2], why: d[3], slice: d[4], status: d[5] });
      }
    });
    return { behaviours: behaviours, deviations: deviations };
  }

  // ---------- shared fragments ----------

  function badge(text, kind) {
    return '<span class="badge badge-' + (kind || statusKey(text)) + '">' + esc(text) + '</span>';
  }

  function fieldGrid(fields, skip) {
    return '<dl class="fields">' + fields.filter(function (f) {
      return !skip || skip.indexOf(f.key) === -1;
    }).map(function (f) {
      return '<dt>' + esc(f.key) + '</dt><dd>' + md.render(f.value) + '</dd>';
    }).join('') + '</dl>';
  }

  function progressBar(pct, state) {
    return '<div class="progress" role="progressbar" aria-valuenow="' + pct + '" aria-valuemin="0" aria-valuemax="100">' +
      '<span class="progress-fill state-' + state + '" style="width:' + pct + '%"></span></div>';
  }

  /** Short intro of a doc (everything before the first "## " heading after the title). */
  function intro(src) {
    var lines = src.replace(/\r/g, '').split('\n');
    var out = [];
    for (var i = 1; i < lines.length; i++) { if (/^## /.test(lines[i])) break; out.push(lines[i]); }
    return out.join('\n');
  }

  /** Raw markdown of a doc between "## start" (inclusive) and the next "---" or "## stop". */
  function sectionRange(src, startPattern, stopPattern) {
    var lines = src.replace(/\r/g, '').split('\n');
    var out = [];
    var on = false;
    var inFence = false;
    for (var i = 0; i < lines.length; i++) {
      var l = lines[i];
      if (/^\s*```/.test(l)) inFence = !inFence;
      if (!inFence && /^## /.test(l)) {
        if (startPattern.test(l)) on = true;
        else if (on && stopPattern.test(l)) break;
      }
      if (!inFence && on && /^---\s*$/.test(l)) break;
      if (on) out.push(l);
    }
    return out.join('\n');
  }

  // ---------- views ----------

  var STAGES = [
    { label: 'Stripes + JSP', waves: [] },
    { label: 'Hosted in Boot 2.7', waves: [0, 1, 2] },
    { label: 'Spring MVC + Thymeleaf', waves: [3] },
    { label: 'Boot 3 + JPA', waves: [4, 5] },
    { label: 'REST API', waves: [6] },
    { label: 'React (Vite) SPA', waves: [7, 8, 9] }
  ];

  function viewHome() {
    var waves = model.waves;
    var slices = [].concat.apply([], waves.map(function (w) { return w.slices; }));
    var done = slices.filter(function (s) { return s.key === 'done'; }).length;
    var wavesDone = waves.filter(function (w) { return w.state === 'done'; }).length;
    var current = waves.filter(function (w) { return w.state !== 'done'; })[0];
    var unresolved = model.bugs.filter(function (b) { return /open|mitigated|deferred/i.test(b.status); });
    var latest = model.devlog[0];

    var stageReached = 0;
    STAGES.forEach(function (st, idx) {
      if (!st.waves.length || st.waves.some(function (n) {
        var w = waves.filter(function (x) { return x.n === n; })[0];
        return w && (w.done || w.wip);
      })) stageReached = idx;
    });

    var html = '' +
      '<section class="hero">' +
        '<p class="eyebrow">Living devlog · documentation · migration plan</p>' +
        '<h1>Bugzooky: from Stripes to Spring Boot and React</h1>' +
        '<p class="lede">An incremental, strangler-fig migration of the Stripes framework\'s demo bug tracker to a ' +
        'Spring Boot REST API and a React (Vite) front end. Every step is a small slice that keeps the app working.</p>' +
        '<p class="repo-links"><a href="' + REPO.code + '" target="_blank" rel="noopener">Code on GitHub ↗</a>' +
        '<a href="' + REPO.issues + '" target="_blank" rel="noopener">Issues ↗</a>' +
        '<a href="' + REPO.board + '" target="_blank" rel="noopener">Board ↗</a></p>' +
        '<ol class="pipeline">' + STAGES.map(function (st, idx) {
          var cls = idx < stageReached ? 'past' : idx === stageReached ? 'now' : 'next';
          return '<li class="' + cls + '"><span>' + esc(st.label) + '</span></li>';
        }).join('') + '</ol>' +
      '</section>' +

      '<section class="stats">' +
        stat(done + '<small> / ' + slices.length + '</small>', 'slices done') +
        stat(wavesDone + '<small> / ' + waves.length + '</small>', 'waves complete') +
        stat(current ? 'Wave ' + current.n : '—', current ? esc(current.title) : 'all done') +
        stat(String(unresolved.length), 'unresolved bugs &amp; risks', '#/bugs') +
        stat(parityCovered('HTML') + '<small> / ' + parityApplicable('HTML') + '</small>', 'behaviours under golden test', '#/quality') +
      '</section>' +

      '<section><div class="section-head"><h2>Roadmap</h2><a href="#/plan">Full plan →</a></div>' +
        '<div class="waves">' + waves.map(function (w) {
          return '<a class="wave-tile state-' + w.state + '" href="#/plan/wave-' + w.n + '">' +
            '<span class="wave-n">Wave ' + w.n + '</span>' +
            '<span class="wave-title">' + esc(w.title) + '</span>' +
            progressBar(w.pct, w.state) +
            '<span class="wave-count">' + w.done + ' / ' + w.total + ' slices</span></a>';
        }).join('') + '</div></section>' +

      '<div class="two-col">' +
        '<section><div class="section-head"><h2>Latest from the devlog</h2><a href="#/devlog">All entries →</a></div>' +
          (latest ? devlogCard(latest, true) : '<p>No entries yet.</p>') + '</section>' +
        '<section><div class="section-head"><h2>Where to go</h2></div><div class="cards">' +
          card('#/plan', 'Plan', 'PRD: epics, features, user stories, and every wave broken into commit-sized slices.') +
          card('#/quality', 'Quality & Parity', 'The golden behaviour inventory, test coverage per layer, deviations, and guardrails.') +
          card('#/devlog', 'Devlog', 'What changed in each slice, why we did it that way, and what we learned.') +
          card('#/design', 'Design', 'Daylight: the look the app is being rebuilt in, its colours and components, and every screen in light and dark.') +
          card('#/gallery', 'Gallery', 'Screenshots slice by slice: the legacy screens first, then each new UI as it lands.') +
          card('#/bugs', 'Bugs & Mitigations', 'Every error, environment problem and legacy risk, with root cause and fix.') +
          card('#/guide', 'How we work', 'The slice loop, commit conventions, and how to run the app and this site.') +
        '</div></section>' +
      '</div>';
    main.innerHTML = html;
  }

  function stat(value, label, href) {
    var inner = '<span class="stat-value">' + value + '</span><span class="stat-label">' + label + '</span>';
    return href ? '<a class="stat" href="' + href + '">' + inner + '</a>' : '<div class="stat">' + inner + '</div>';
  }

  function card(href, title, text) {
    return '<a class="card" href="' + href + '"><strong>' + esc(title) + '</strong><span>' + esc(text) + '</span></a>';
  }

  function viewPlan(target) {
    var filter = 'all';
    var prdHtml = md.render(docs.prd.replace(/^# .*\n/, ''));
    var toc = [];
    prdHtml.replace(/<h2 id="([^"]+)">(.*?)<\/h2>/g, function (m, id, text) { toc.push({ id: id, text: text }); });

    main.innerHTML = '' +
      '<header class="page-head"><p class="eyebrow">Plan</p><h1>Waves and slices</h1>' +
      '<p class="lede">One slice = one commit. Status comes live from the tables in <code>docs/PRD.md</code>.</p></header>' +
      '<div class="filters" role="group" aria-label="Filter slices">' +
        ['all', 'done', 'wip', 'planned'].map(function (f) {
          var label = { all: 'All', done: '✅ Done', wip: '🔄 In progress', planned: '⬜ Planned' }[f];
          return '<button class="chip' + (f === 'all' ? ' active' : '') + '" data-filter="' + f + '">' + label + '</button>';
        }).join('') +
      '</div>' +
      '<div class="board">' + model.waves.map(function (w) {
        return '<section class="wave-card state-' + w.state + '" id="wave-' + w.n + '">' +
          '<header><span class="wave-n">Wave ' + w.n + '</span><h3>' + esc(w.title) + '</h3>' +
          badge(w.done + ' / ' + w.total, w.state) + '</header>' +
          progressBar(w.pct, w.state) +
          (w.exit ? '<p class="exit"><strong>Exit criteria:</strong> ' + md.inline(w.exit) + '</p>' : '') +
          '<ul class="slices">' + w.slices.map(function (s) {
            return '<li class="slice s-' + s.key + '" id="' + s.id + '" data-key="' + s.key + '">' +
              '<span class="slice-id">' + s.id + '</span>' +
              '<span class="slice-title">' + md.inline(s.title) + '<small>' + md.inline(s.ref) + '</small></span>' +
              badge(s.status.replace(/^[^\w]+/, ''), s.key) + '</li>';
          }).join('') + '</ul></section>';
      }).join('') + '</div>' +
      '<p class="empty" id="no-slices" hidden>No slices have this status. A slice goes from Planned to Done in one commit, so In progress is usually empty.</p>' +
      '<div class="doc-layout"><aside class="toc"><p class="toc-title">PRD contents</p><ul>' +
        toc.map(function (t) { return '<li><a href="#/plan/' + t.id + '">' + t.text.replace(/<[^>]+>/g, '') + '</a></li>'; }).join('') +
      '</ul></aside><article class="prose" id="prd">' + prdHtml + '</article></div>';

    main.querySelectorAll('[data-filter]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        filter = btn.getAttribute('data-filter');
        main.querySelectorAll('[data-filter]').forEach(function (b) { b.classList.toggle('active', b === btn); });
        main.querySelectorAll('.slice').forEach(function (li) {
          li.hidden = filter !== 'all' && li.getAttribute('data-key') !== filter;
        });
        main.querySelectorAll('.wave-card').forEach(function (card) {
          card.hidden = !card.querySelector('.slice:not([hidden])');
        });
        main.querySelector('#no-slices').hidden = !!main.querySelector('.wave-card:not([hidden])');
      });
    });
    focusTarget(target);
  }

  function devlogCard(e, compact) {
    var skip = compact ? ['Wave / slice', 'Status', 'Learned', 'Verified by', 'Commit', 'Bugs', 'Next', 'Why this way'] : ['Wave / slice', 'Status'];
    return '<article class="entry">' +
      '<header><time>' + esc(e.date) + '</time><h3>' + md.inline(e.title) + '</h3>' +
      '<div class="entry-meta">' + (e.slice ? '<span class="pill">' + md.inline(e.slice) + '</span>' : '') +
      (e.status ? badge(e.status) : '') + '</div></header>' +
      fieldGrid(e.fields, skip) + (compact ? '' : shotsFor(e.slice)) + '</article>';
  }

  /** Thumbnails of the gallery shots taken in this devlog entry's slice. */
  function shotsFor(sliceText) {
    var m = String(sliceText).match(/W\d+\.S\d+/);
    if (!m) return '';
    var shots = model.gallery.filter(function (s) { return s.slice === m[0]; });
    if (!shots.length) return '';
    return '<div class="entry-shots"><span class="muted">Screenshots</span><div class="shots-row">' +
      shots.map(function (s) { return shotFigure(s, true); }).join('') + '</div></div>';
  }

  function viewGallery() {
    var shots = model.gallery;
    var waves = [];
    shots.forEach(function (s) { var w = s.wave == null ? 'Other' : s.wave; if (waves.indexOf(w) === -1) waves.push(w); });
    main.innerHTML = '' +
      '<header class="page-head"><p class="eyebrow">Living document</p><h1>Gallery</h1>' +
      '<div class="prose">' + md.render(intro(docs.gallery)) + '</div></header>' +
      '<details class="howto"><summary>How to add a screenshot</summary><div class="prose">' +
        md.render(sectionRange(docs.gallery, /^## How to add/, /^## Shots/)) + '</div></details>' +
      (shots.length ? waves.map(function (w) {
        var inWave = shots.filter(function (s) { return (s.wave == null ? 'Other' : s.wave) === w; });
        return '<section class="gallery-wave"><h2>' + (w === 'Other' ? 'Other' : 'Wave ' + w) +
          ' <span class="muted">(' + inWave.length + ')</span></h2><div class="gallery-grid">' +
          inWave.map(function (s) { return shotFigure(s, false); }).join('') + '</div></section>';
      }).join('') : '<p class="empty">No screenshots yet.</p>');
    wireLightbox(main);
  }

  function viewDevlog() {
    main.innerHTML = '' +
      '<header class="page-head"><p class="eyebrow">Living document</p><h1>Devlog</h1>' +
      '<div class="prose">' + md.render(intro(docs.devlog)) + '</div></header>' +
      '<details class="howto"><summary>How to write an entry (template and example)</summary><div class="prose">' +
        md.render(sectionRange(docs.devlog, /^## How to write/, /^## Entries/)) + '</div></details>' +
      '<div class="toolbar"><input type="search" id="q" placeholder="Search entries… (e.g. VFS, W0.S4, BUG-002)" aria-label="Search devlog">' +
      '<span class="count" id="count"></span></div>' +
      '<div class="timeline" id="list"></div>';
    var list = document.getElementById('list');
    var q = document.getElementById('q');
    function draw() {
      var term = q.value.trim().toLowerCase();
      var items = model.devlog.filter(function (e) { return !term || e.text.toLowerCase().indexOf(term) !== -1; });
      list.innerHTML = items.map(function (e) { return devlogCard(e, false); }).join('') || '<p class="empty">No entries match.</p>';
      document.getElementById('count').textContent = items.length + ' of ' + model.devlog.length + ' entries';
      wireLightbox(list);
    }
    q.addEventListener('input', draw);
    draw();
  }

  function viewBugs(target) {
    var state = { type: 'all', status: 'all' };
    var counts = {};
    model.bugs.forEach(function (b) { var k = statusKey(b.status); counts[k] = (counts[k] || 0) + 1; });

    main.innerHTML = '' +
      '<header class="page-head"><p class="eyebrow">Living document</p><h1>Bugs &amp; Mitigations</h1>' +
      '<div class="prose">' + md.render(intro(docs.bugs)) + '</div></header>' +
      '<section class="stats small">' +
        stat(String(model.bugs.length), 'entries') +
        stat(String(counts.open || 0), 'open') +
        stat(String(counts.wip || 0), 'mitigated') +
        stat(String(counts.done || 0), 'fixed') +
        stat(String(counts.parked || 0), 'deferred / won\'t fix') +
      '</section>' +
      '<details class="howto"><summary>Conventions and entry template</summary><div class="prose">' +
        md.render(sectionRange(docs.bugs, /^## Conventions/, /^## Bugs/)) + '</div></details>' +
      '<div class="toolbar">' +
        '<div class="filters" role="group" aria-label="Filter by type">' +
          [['all', 'All types'], ['BUG', 'Bugs'], ['ENV', 'Environment'], ['RISK', 'Legacy risks']].map(function (t, i) {
            return '<button class="chip' + (i === 0 ? ' active' : '') + '" data-type="' + t[0] + '">' + t[1] + '</button>';
          }).join('') + '</div>' +
        '<select id="status" aria-label="Filter by status"><option value="all">Any status</option>' +
          ['Open', 'Mitigated', 'Fixed', 'Deferred', "Won't fix"].map(function (s) { return '<option>' + s + '</option>'; }).join('') +
        '</select>' +
        '<input type="search" id="q" placeholder="Search…" aria-label="Search bugs">' +
      '</div>' +
      '<div class="bug-list" id="list"></div>';

    var list = document.getElementById('list');
    var q = document.getElementById('q');
    function draw() {
      var term = q.value.trim().toLowerCase();
      var items = model.bugs.filter(function (b) {
        return (state.type === 'all' || b.type === state.type) &&
          (state.status === 'all' || b.status.toLowerCase() === state.status.toLowerCase()) &&
          (!term || b.text.toLowerCase().indexOf(term) !== -1);
      });
      list.innerHTML = items.map(function (b) {
        return '<article class="bug sev-' + esc(b.severity.toLowerCase()) + '" id="' + b.id + '">' +
          '<header><span class="bug-id">' + b.id + '</span><h3>' + md.inline(b.title) + '</h3>' +
          '<div class="entry-meta">' + badge(b.status) + '<span class="sev">' + esc(b.severity) + '</span>' +
          '<span class="found">' + md.inline(b.found) + '</span></div></header>' +
          fieldGrid(b.fields, ['Status', 'Severity', 'Found']) + '</article>';
      }).join('') || '<p class="empty">Nothing matches these filters.</p>';
    }
    main.querySelectorAll('[data-type]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        state.type = btn.getAttribute('data-type');
        main.querySelectorAll('[data-type]').forEach(function (b) { b.classList.toggle('active', b === btn); });
        draw();
      });
    });
    document.getElementById('status').addEventListener('change', function (e) { state.status = e.target.value; draw(); });
    q.addEventListener('input', draw);
    draw();
    focusTarget(target);
  }

  function parityApplicable(layer) {
    return model.parity.behaviours.filter(function (b) { return b.cov[layer].key !== 'na'; }).length;
  }
  function parityCovered(layer) {
    return model.parity.behaviours.filter(function (b) { return b.cov[layer].key === 'done'; }).length;
  }

  function viewQuality(target) {
    var p = model.parity;
    var groups = [];
    p.behaviours.forEach(function (b) { if (groups.indexOf(b.group) === -1) groups.push(b.group); });
    var devCounts = {};
    p.deviations.forEach(function (d) { devCounts[d.status] = (devCounts[d.status] || 0) + 1; });
    var defects = p.behaviours.filter(function (b) { return /BUG-\d{3}/.test(b.behaviour); }).length;
    var strategyHtml = md.render(docs.strategy.replace(/^# .*\n/, ''));
    var toc = [];
    strategyHtml.replace(/<h2 id="([^"]+)">(.*?)<\/h2>/g, function (m, id, text) { toc.push({ id: id, text: text }); });

    main.innerHTML = '' +
      '<header class="page-head"><p class="eyebrow">Quality &amp; parity</p><h1>Is it still true to the original?</h1>' +
      '<div class="prose">' + md.render(intro(docs.parity)) + '</div></header>' +

      '<section class="stats small">' +
        stat(String(p.behaviours.length), 'legacy behaviours inventoried') +
        stat(String(defects), 'known legacy defects in the inventory') +
        stat(String(p.deviations.length), 'deviations in the ledger', '#/quality/deviation-ledger') +
        stat(String(devCounts.Approved || 0) + '<small> / ' + String((devCounts.Implemented || 0)) + '</small>', 'approved / implemented') +
      '</section>' +

      '<section><div class="section-head"><h2>Coverage by layer</h2><a href="#/quality/strategy">How the layers work →</a></div>' +
        '<div class="coverage">' + LAYERS.map(function (layer) {
          var total = parityApplicable(layer);
          var done = parityCovered(layer);
          var pct = total ? Math.round(done / total * 100) : 0;
          var state = total && done === total ? 'done' : done ? 'wip' : 'planned';
          var label = { Smoke: 'Smoke suite', Golden: 'Golden master (HTTP)', HTML: 'Parity · HTML driver', API: 'Parity · REST driver', SPA: 'Parity · Playwright driver' }[layer];
          return '<div class="cov-row"><span class="cov-label">' + label + '</span>' + progressBar(pct, state) +
            '<span class="cov-count">' + done + ' / ' + total + '</span></div>';
        }).join('') + '</div></section>' +

      '<section id="inventory"><div class="section-head"><h2>Behaviour inventory (golden set)</h2></div>' +
        '<div class="toolbar"><div class="filters" role="group" aria-label="Filter by area">' +
          '<button class="chip active" data-group="all">All</button>' +
          groups.map(function (g) { return '<button class="chip" data-group="' + esc(g) + '">' + esc(g) + '</button>'; }).join('') +
        '</div><input type="search" id="q" placeholder="Search behaviours… (e.g. bulk, BUG-008, 500)" aria-label="Search behaviours"></div>' +
        '<div class="table-wrap"><table class="matrix"><thead><tr><th>ID</th><th>Area</th><th>Legacy behaviour (oracle)</th><th>Policy</th>' +
          LAYERS.map(function (l) { return '<th class="c">' + l + '</th>'; }).join('') + '</tr></thead><tbody id="rows"></tbody></table></div>' +
      '</section>' +

      '<section id="deviation-ledger"><div class="section-head"><h2>Deviation ledger</h2></div>' +
        '<p class="muted">Every intentional difference from the original. Golden files may only change together with an entry here (GR-04).</p>' +
        '<div class="table-wrap"><table><thead><tr><th>ID</th><th>Behaviours</th><th>Change</th><th>Why</th><th>Slice</th><th>Status</th></tr></thead><tbody>' +
        p.deviations.map(function (d) {
          return '<tr id="' + d.id + '"><td><strong>' + d.id + '</strong></td><td>' + md.inline(d.behaviours) + '</td><td>' + md.inline(d.change) +
            '</td><td>' + md.inline(d.why) + '</td><td>' + md.inline(d.slice) + '</td><td>' + badge(d.status, devStatusKey(d.status)) + '</td></tr>';
        }).join('') + '</tbody></table></div></section>' +

      '<section id="scorecard-history"><div class="section-head"><h2>Scorecard history</h2></div>' +
        '<article class="prose">' + md.render(docs.scorecards.replace(/^# .*\n/, '')) + '</article></section>' +

      '<div class="doc-layout" id="strategy"><aside class="toc"><p class="toc-title">Quality strategy</p><ul>' +
        toc.map(function (t) { return '<li><a href="#/quality/' + t.id + '">' + t.text.replace(/<[^>]+>/g, '') + '</a></li>'; }).join('') +
      '</ul></aside><article class="prose"><h1>Quality strategy</h1>' + strategyHtml + '</article></div>';

    var state = { group: 'all' };
    var q = document.getElementById('q');
    function draw() {
      var term = q.value.trim().toLowerCase();
      document.getElementById('rows').innerHTML = p.behaviours.filter(function (b) {
        var hay = (b.id + ' ' + b.area + ' ' + b.behaviour + ' ' + b.policy).toLowerCase();
        return (state.group === 'all' || b.group === state.group) && (!term || hay.indexOf(term) !== -1);
      }).map(function (b) {
        return '<tr id="' + b.id + '"><td class="nowrap"><strong>' + b.id + '</strong></td><td>' + esc(b.area) + '</td><td>' + md.inline(b.behaviour) +
          '</td><td>' + md.inline(b.policy) + '</td>' + LAYERS.map(function (l) {
            var c = b.cov[l];
            return '<td class="c cov-' + c.key + '" title="' + l + ': ' + esc(c.text) + '">' + esc(c.text) + '</td>';
          }).join('') + '</tr>';
      }).join('') || '<tr><td colspan="9" class="empty">No behaviours match.</td></tr>';
    }
    main.querySelectorAll('[data-group]').forEach(function (btn) {
      btn.addEventListener('click', function () {
        state.group = btn.getAttribute('data-group');
        main.querySelectorAll('[data-group]').forEach(function (b) { b.classList.toggle('active', b === btn); });
        draw();
      });
    });
    q.addEventListener('input', draw);
    draw();
    focusTarget(target);
  }

  function devStatusKey(status) {
    var s = status.toLowerCase();
    if (/implemented/.test(s)) return 'done';
    if (/approved/.test(s)) return 'wip';
    if (/rejected/.test(s)) return 'parked';
    if (/review/.test(s)) return 'open';
    return 'planned';
  }

  /** The design specification (design.md) with the Wave 10 mock-up shots under it. */
  function viewDesign() {
    // Links to the mock-up pages are relative to docs/, like the gallery's images.
    var html = md.render(docs.design).replace(/href="(design\/[^"]+)"/g, function (m, path) {
      return 'href="' + esc(imageUrl(path)) + '" target="_blank" rel="noopener"';
    });
    var shots = model.gallery.filter(function (s) { return s.wave === 10; });
    main.innerHTML = '<article class="prose guide">' + html + '</article>' +
      (shots.length ? '<section class="gallery-wave"><h2>The mock-ups <span class="muted">(' + shots.length +
        ')</span></h2><div class="gallery-grid">' + shots.map(function (s) { return shotFigure(s, false); }).join('') +
        '</div></section>' : '');
    wireLightbox(main);
  }

  function viewGuide() {
    main.innerHTML = '<article class="prose guide">' + md.render(docs.guide) + '</article>';
  }

  function focusTarget(id) {
    if (!id) { window.scrollTo(0, 0); return; }
    var node = document.getElementById(id) || document.getElementById('row-' + id);
    if (!node) return;
    // Centre a row or a short block; a tall section (a table, the scorecard history) starts at the top,
    // or its heading would scroll out of view.
    var tall = node.getBoundingClientRect().height > window.innerHeight * 0.6;
    node.scrollIntoView({ behavior: 'smooth', block: tall ? 'start' : 'center' });
    node.classList.remove('flash');
    void node.offsetWidth;
    node.classList.add('flash');
  }

  // ---------- diagrams (Mermaid) ----------

  // Diagrams in the docs are always Mermaid (docs/README.md, GR-17). The library is loaded only when
  // a page has a diagram, from a pinned version. If it can't load, the diagram's source text stays visible.
  var MERMAID_URL = 'https://cdn.jsdelivr.net/npm/mermaid@11.4.1/dist/mermaid.min.js';
  var mermaidReady = null;

  function loadMermaid() {
    if (!mermaidReady) {
      mermaidReady = new Promise(function (resolve, reject) {
        var s = document.createElement('script');
        s.src = MERMAID_URL;
        s.crossOrigin = 'anonymous';
        s.onload = function () { window.mermaid ? resolve(window.mermaid) : reject(new Error('mermaid global missing')); };
        s.onerror = function () { mermaidReady = null; reject(new Error('Could not load ' + MERMAID_URL)); };
        document.head.appendChild(s);
      });
    }
    return mermaidReady;
  }

  function renderDiagrams(redraw) {
    var nodes = [].slice.call(main.querySelectorAll('pre.mermaid'));
    if (redraw) nodes.forEach(function (n) { n.removeAttribute('data-processed'); n.textContent = n.getAttribute('data-src'); });
    nodes = nodes.filter(function (n) { return !n.hasAttribute('data-processed'); });
    if (!nodes.length) return Promise.resolve();
    return loadMermaid().then(function (mermaid) {
      var dark = document.documentElement.getAttribute('data-theme') === 'dark';
      mermaid.initialize({ startOnLoad: false, securityLevel: 'strict', theme: dark ? 'dark' : 'default', fontFamily: 'inherit' });
      return mermaid.run({ nodes: nodes });
    }).catch(function (err) {
      nodes.forEach(function (n) { n.classList.add('mermaid-fallback'); n.title = 'Diagram not rendered: ' + err.message; });
      console.warn('Mermaid:', err.message);
    });
  }

  // ---------- router ----------

  function route() {
    var parts = location.hash.replace(/^#\/?/, '').split('/');
    var page = parts[0] || '';
    var target = parts.slice(1).join('/') || '';
    document.querySelectorAll('.nav a').forEach(function (a) {
      a.classList.toggle('active', a.getAttribute('data-route') === page);
    });
    document.getElementById('nav').classList.remove('open');
    var titles = { '': 'Home', plan: 'Plan', devlog: 'Devlog', bugs: 'Bugs & Mitigations', guide: 'How we work', quality: 'Quality & Parity', gallery: 'Gallery', design: 'Design' };
    document.title = (titles[page] || 'Home') + ' · Bugzooky Modernization';
    if (page === 'plan') viewPlan(target);
    else if (page === 'quality') viewQuality(target);
    else if (page === 'devlog') viewDevlog();
    else if (page === 'bugs') viewBugs(target);
    else if (page === 'guide') viewGuide();
    else if (page === 'gallery') viewGallery();
    else if (page === 'design') viewDesign();
    else viewHome();
    renderDiagrams(false);
  }

  // ---------- boot ----------

  function setupChrome() {
    document.getElementById('theme-toggle').addEventListener('click', function () {
      var root = document.documentElement;
      var next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
      root.setAttribute('data-theme', next);
      localStorage.setItem('bz-theme', next);
      renderDiagrams(true);
    });
    var toggle = document.querySelector('.nav-toggle');
    toggle.addEventListener('click', function () {
      var nav = document.getElementById('nav');
      nav.classList.toggle('open');
      toggle.setAttribute('aria-expanded', nav.classList.contains('open'));
    });
  }

  function load() {
    var keys = Object.keys(SOURCES);
    // A deployable build (java scripts/BuildDocsSite.java) bakes the markdown into content.js as
    // window.BZ_DOCS, so the site needs no ../*.md next to it. In development we fetch the live files.
    var baked = window.BZ_DOCS;
    return Promise.all(keys.map(function (k) {
      if (baked) {
        return baked[k] != null ? baked[k] : Promise.reject(new Error('content.js has no "' + k + '"'));
      }
      return fetch(SOURCES[k], { cache: 'no-cache' }).then(function (r) {
        if (!r.ok) throw new Error(SOURCES[k] + ' → HTTP ' + r.status);
        return r.text();
      });
    })).then(function (texts) {
      keys.forEach(function (k, i) { docs[k] = texts[i]; });
      model.waves = parsePlan(docs.prd);
      model.devlog = parseDevlog(docs.devlog);
      model.bugs = parseBugs(docs.bugs);
      model.parity = parseParity(docs.parity);
      model.gallery = parseGallery(docs.gallery);
      var updated = docs.prd.match(/\*\*Last updated\*\*\s*\|\s*([^|]+)\|/);
      if (updated) document.getElementById('footer-updated').textContent = 'Plan last updated ' + updated[1].trim();
    });
  }

  setupChrome();
  load().then(function () {
    window.addEventListener('hashchange', route);
    route();
  }).catch(function (err) {
    main.innerHTML = '<section class="error-box"><h1>Could not load the docs</h1>' +
      '<p>This site reads the markdown files in <code>docs/</code> with <code>fetch</code>, so it has to be served ' +
      'over HTTP. Opening it straight from disk (<code>file://</code>) won\'t work.</p>' +
      '<pre><code>jwebserver -d &lt;absolute path to&gt;\\bugzooky-boot\\docs -p 8000</code></pre>' +
      '<p>Then open <code>http://localhost:8000/site/</code>. To deploy the site somewhere, build the ' +
      'self-contained copy with <code>java scripts/BuildDocsSite.java</code> and upload ' +
      '<code>dist/docs-site/</code>.</p><p class="muted">' + esc(err.message) + '</p></section>';
  });
})();
