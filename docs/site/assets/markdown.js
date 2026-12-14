/*
 * Minimal, dependency-free markdown renderer covering what our docs use:
 * headings, paragraphs, nested lists, task lists, blockquotes, fenced code, tables,
 * horizontal rules, and inline code / bold / italic / links.
 * It also links IDs: BUG-001 / ENV-001 / RISK-001 → bugs page, W3.S4 → plan page.
 */
(function (global) {
  'use strict';

  var MD_ROUTES = {
    'PRD.md': '#/plan',
    'devlog.md': '#/devlog',
    'bugs-and-mitigations.md': '#/bugs',
    'README.md': '#/guide',
    'parity-matrix.md': '#/quality',
    'quality-strategy.md': '#/quality/strategy',
    'gallery.md': '#/gallery',
    'design.md': '#/design',
    'scorecards.md': '#/quality/scorecard-history'
  };

  function esc(s) {
    return String(s)
      .replace(/&/g, '&amp;').replace(/</g, '&lt;')
      .replace(/>/g, '&gt;').replace(/"/g, '&quot;');
  }

  function slug(s) {
    return String(s).toLowerCase()
      .replace(/<[^>]+>/g, '')
      .replace(/&[a-z]+;/g, '')
      .replace(/[^a-z0-9\s-]/g, '')
      .trim().replace(/\s+/g, '-');
  }

  function linkFor(href) {
    var parts = href.split('#');
    var file = parts[0].split('/').pop();
    if (MD_ROUTES[file]) {
      // parity-matrix.md#deviation-ledger → #/quality/deviation-ledger
      return parts[1] ? MD_ROUTES[file].split('/').slice(0, 2).join('/') + '/' + parts[1] : MD_ROUTES[file];
    }
    return href;
  }

  function inline(s) {
    // Swap code spans for placeholders first, so emphasis can wrap around them
    // (e.g. **Context path `/examples`.**) and nothing inside code gets formatted.
    var codes = [];
    var src = String(s).replace(/`([^`]+)`/g, function (m, c) {
      codes.push('<code>' + esc(c) + '</code>');
      return '\u0000' + (codes.length - 1) + '\u0000';
    });
    return [src].map(function (part) {
      var t = esc(part);
      // <https://…> autolinks
      t = t.replace(/&lt;(https?:\/\/[^\s&]+)&gt;/g, function (m, url) {
        return '<a href="' + url + '" target="_blank" rel="noopener">' + url + '</a>';
      });
      t = t.replace(/\[([^\]]+)\]\(([^)\s]+)\)/g, function (m, text, href) {
        var target = linkFor(href);
        var ext = /^https?:/.test(target) ? ' target="_blank" rel="noopener"' : '';
        return '<a href="' + target + '"' + ext + '>' + text + '</a>';
      });
      t = t.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
      t = t.replace(/(^|[^*\w])\*([^*\s][^*]*?)\*(?![\w*])/g, '$1<em>$2</em>');
      t = t.replace(/(^|[^\w\/#>-])((?:BUG|ENV|RISK)-\d{3})(?![\w-])/g,
        '$1<a class="ref ref-bug" href="#/bugs/$2">$2</a>');
      t = t.replace(/(^|[^\w\/#>-])((?:BHV|DEV)-\d{3})(?![\w-])/g,
        '$1<a class="ref ref-parity" href="#/quality/$2">$2</a>');
      t = t.replace(/(^|[^\w\/#>.])(W\d+\.S\d+)(?![\w.]*\w)/g,
        '$1<a class="ref ref-slice" href="#/plan/$2">$2</a>');
      return t.replace(/\u0000(\d+)\u0000/g, function (m, n) { return codes[+n]; });
    }).join('');
  }

  var RE = {
    blank: /^\s*$/,
    fence: /^\s*```(\w*)\s*$/,
    heading: /^(#{1,6})\s+(.*?)\s*#*\s*$/,
    hr: /^\s*(-{3,}|\*{3,}|_{3,})\s*$/,
    quote: /^\s*>\s?/,
    item: /^(\s*)([-*+]|\d+[.)])\s+(.*)$/,
    tableSep: /^\s*\|?\s*:?-{2,}:?\s*(\|\s*:?-{2,}:?\s*)*\|?\s*$/
  };

  function indentOf(line) { return line.match(/^\s*/)[0].length; }

  function isBlockStart(line) {
    return RE.fence.test(line) || RE.heading.test(line) || RE.hr.test(line) ||
      RE.quote.test(line) || RE.item.test(line) || /^\s*\|/.test(line);
  }

  function splitRow(line) {
    var s = line.trim();
    if (s.charAt(0) === '|') s = s.slice(1);
    if (s.charAt(s.length - 1) === '|') s = s.slice(0, -1);
    return s.split('|').map(function (c) { return c.trim(); });
  }

  function renderTable(lines) {
    var head = splitRow(lines[0]);
    var body = lines.slice(2).map(splitRow);
    var h = '<div class="table-wrap"><table><thead><tr>' +
      head.map(function (c) { return '<th>' + inline(c) + '</th>'; }).join('') +
      '</tr></thead><tbody>';
    body.forEach(function (r) {
      var first = r[0] || '';
      var idAttr = /^W\d+\.S\d+$/.test(first) ? ' id="row-' + first + '"' : '';
      h += '<tr' + idAttr + '>' + r.map(function (c) { return '<td>' + inline(c) + '</td>'; }).join('') + '</tr>';
    });
    return h + '</tbody></table></div>';
  }

  function renderList(lines) {
    var m0 = lines[0].match(RE.item);
    var base = m0[1].length;
    var ordered = /\d/.test(m0[2]);
    var items = [];
    lines.forEach(function (line) {
      var m = line.match(RE.item);
      if (m && m[1].length === base) {
        items.push({ first: m[3], rest: [], contentIndent: base + m[2].length + 1 });
      } else if (items.length) {
        items[items.length - 1].rest.push(line);
      }
    });
    var html = items.map(function (it) {
      var rest = it.rest.map(function (l) {
        var cut = Math.min(indentOf(l), it.contentIndent);
        return l.slice(cut);
      });
      // Lazy paragraph continuation: plain lines right after the first line join it.
      var text = it.first;
      while (rest.length && !RE.blank.test(rest[0]) && !isBlockStart(rest[0])) {
        text += ' ' + rest.shift().trim();
      }
      var cls = '';
      var task = text.match(/^\[([ xX])\]\s+(.*)$/);
      if (task) {
        cls = ' class="task"';
        text = '<input type="checkbox" disabled' + (task[1] !== ' ' ? ' checked' : '') + '> ' + inline(task[2]);
      } else {
        text = inline(text);
      }
      var sub = rest.join('\n').trim() ? render(rest.join('\n')) : '';
      return '<li' + cls + '>' + text + sub + '</li>';
    }).join('');
    return ordered ? '<ol>' + html + '</ol>' : '<ul>' + html + '</ul>';
  }

  function render(src) {
    var lines = String(src).replace(/\r/g, '').split('\n');
    var out = [];
    var i = 0;
    while (i < lines.length) {
      var line = lines[i];
      if (RE.blank.test(line)) { i++; continue; }

      var f = line.match(RE.fence);
      if (f) {
        var code = [];
        i++;
        while (i < lines.length && !RE.fence.test(lines[i])) code.push(lines[i++]);
        i++;
        if (f[1] === 'mermaid') {
          // Rendered to SVG by app.js (renderDiagrams). The source stays in data-src so the diagram
          // can be redrawn when the theme changes, and is shown as-is if Mermaid can't load.
          var src = esc(code.join('\n'));
          out.push('<pre class="mermaid" data-src="' + src + '">' + src + '</pre>');
        } else {
          out.push('<pre><code' + (f[1] ? ' class="lang-' + f[1] + '"' : '') + '>' + esc(code.join('\n')) + '</code></pre>');
        }
        continue;
      }

      var h = line.match(RE.heading);
      if (h) {
        var level = h[1].length;
        var content = inline(h[2]);
        out.push('<h' + level + ' id="' + slug(h[2]) + '">' + content + '</h' + level + '>');
        i++;
        continue;
      }

      if (RE.hr.test(line)) { out.push('<hr>'); i++; continue; }

      if (RE.quote.test(line)) {
        var q = [];
        while (i < lines.length && RE.quote.test(lines[i])) q.push(lines[i++].replace(RE.quote, ''));
        out.push('<blockquote>' + render(q.join('\n')) + '</blockquote>');
        continue;
      }

      if (/^\s*\|/.test(line) && i + 1 < lines.length && RE.tableSep.test(lines[i + 1])) {
        var t = [];
        while (i < lines.length && /^\s*\|/.test(lines[i])) t.push(lines[i++]);
        out.push(renderTable(t));
        continue;
      }

      var m = line.match(RE.item);
      if (m) {
        var base = m[1].length;
        var block = [];
        while (i < lines.length) {
          var l = lines[i];
          if (RE.blank.test(l)) {
            var j = i + 1;
            while (j < lines.length && RE.blank.test(lines[j])) j++;
            if (j < lines.length && (indentOf(lines[j]) > base ||
                (RE.item.test(lines[j]) && indentOf(lines[j]) === base))) {
              block.push(l); i++; continue;
            }
            break;
          }
          var im = l.match(RE.item);
          if ((im && im[1].length >= base) || indentOf(l) > base ||
              (block.length && !isBlockStart(l) && !RE.blank.test(lines[i - 1]))) {
            block.push(l); i++;
          } else {
            break;
          }
        }
        out.push(renderList(block));
        continue;
      }

      var p = [line];
      i++;
      while (i < lines.length && !RE.blank.test(lines[i]) && !isBlockStart(lines[i])) p.push(lines[i++]);
      out.push('<p>' + inline(p.join(' ')) + '</p>');
    }
    return out.join('\n');
  }

  global.Markdown = { render: render, inline: inline, slug: slug, esc: esc };
})(window);
