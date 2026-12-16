package com.example.web

/**
 * Self-contained DOM chess board reader and SVG move arrow overlay injected into
 * the in-app WebView. Faithfully ports readChessCom, readLichess, readGeneric,
 * and the blue box + arrow overlay from Chess Helper, bridging board snapshots
 * to the native Kotlin engine via window.AndroidChessHelper.
 *
 * Uses event-driven repositioning and throttled polling (no continuous 60fps rAF loop)
 * to keep the WebView renderer lightweight and stable.
 */
object WebBoardBridgeScript {
    val SCRIPT: String = """
        (function() {
          if (window.__androidChessHelperActive) return;
          window.__androidChessHelperActive = true;

          const idx = (file, rank) => (7 - rank) * 8 + file;
          const fileOf = (i) => i % 8;
          const rankOf = (i) => 7 - Math.floor(i / 8);

          function visible(rect) {
            return rect && rect.width >= 120 && rect.height >= 120 && rect.bottom > 0 && rect.right > 0;
          }

          function readChessCom() {
            const el = document.querySelector('wc-chess-board, chess-board');
            if (!el) return null;
            const rect = el.getBoundingClientRect();
            if (!visible(rect)) return null;
            const board = new Array(64).fill('.');
            let count = 0;
            for (const p of el.querySelectorAll('.piece')) {
              let code = null, sq = null;
              for (const c of p.classList) {
                if (/^[wb][pnbrqk]$/.test(c)) code = c;
                else {
                  const m = /^square-([1-8])([1-8])$/.exec(c);
                  if (m) sq = [Number(m[1]) - 1, Number(m[2]) - 1];
                }
              }
              if (!code || !sq) continue;
              board[idx(sq[0], sq[1])] = code[0] === 'w' ? code[1].toUpperCase() : code[1];
              count++;
            }
            if (count < 2) return null;
            const last = [];
            for (const h of el.querySelectorAll('.highlight')) {
              for (const c of h.classList) {
                const m = /^square-([1-8])([1-8])$/.exec(c);
                if (m) last.push(idx(Number(m[1]) - 1, Number(m[2]) - 1));
              }
            }
            const flipped = el.classList.contains('flipped');
            return { board, last: last.length === 2 ? last : [], bottom: flipped ? 'b' : 'w', flipped, el, kind: 'chess.com' };
          }

          function readLichess() {
            let cb = document.querySelector('.main-board cg-board');
            if (!cb) {
              let best = null, bw = 0;
              for (const c of document.querySelectorAll('cg-board')) {
                const w = c.getBoundingClientRect().width;
                if (w > bw) { bw = w; best = c; }
              }
              cb = best;
            }
            if (!cb) return null;
            const rect = cb.getBoundingClientRect();
            if (!visible(rect)) return null;
            const wrap = cb.closest('.cg-wrap');
            const flipped = !!(wrap && wrap.classList.contains('orientation-black'));
            const cw = rect.width / 8, ch = rect.height / 8;
            const toIdx = (el) => {
              const r = el.getBoundingClientRect();
              const c = Math.floor((r.left + r.width / 2 - rect.left) / cw);
              const rw = Math.floor((r.top + r.height / 2 - rect.top) / ch);
              if (c < 0 || c > 7 || rw < 0 || rw > 7) return -1;
              return flipped ? (7 - rw) * 8 + (7 - c) : rw * 8 + c;
            };
            const board = new Array(64).fill('.');
            const roles = { pawn: 'p', knight: 'n', bishop: 'b', rook: 'r', queen: 'q', king: 'k' };
            let count = 0;
            for (const p of cb.querySelectorAll('piece')) {
              const cl = p.classList;
              if (cl.contains('ghost') || cl.contains('dragging') || cl.contains('anim') || cl.contains('fading')) return null;
              const white = cl.contains('white'), black = cl.contains('black');
              let role = null;
              for (const c of cl) if (roles[c]) role = roles[c];
              if (!role || white === black) continue;
              const i = toIdx(p);
              if (i < 0) continue;
              board[i] = white ? role.toUpperCase() : role;
              count++;
            }
            if (count < 2) return null;
            const last = [];
            for (const s of cb.querySelectorAll('square.last-move')) {
              const i = toIdx(s);
              if (i >= 0) last.push(i);
            }
            return { board, last: last.length === 2 ? last : [], bottom: flipped ? 'b' : 'w', flipped, el: cb, kind: 'lichess' };
          }

          const PIECE_SELECTOR = '[data-piece],[data-pc],[data-figure],[data-chess-piece],[data-role],piece,chess-piece,img[alt],img[src],[class*="piece" i],[class*="pawn" i],[class*="knight" i],[class*="bishop" i],[class*="rook" i],[class*="queen" i],[class*="king" i],.wp,.wn,.wb,.wr,.wq,.wk,.bp,.bn,.bb,.br,.bq,.bk';
          const GLYPHS = {'♔':'K','♕':'Q','♖':'R','♗':'B','♘':'N','♙':'P','♚':'k','♛':'q','♜':'r','♝':'b','♞':'n','♟':'p'};
          const WORD_TYPE = { pawn:'p', knight:'n', bishop:'b', rook:'r', queen:'q', king:'k', horse:'n' };

          function pieceFromText(str) {
            if (!str) return null;
            const s = String(str);
            if (s.length > 160) return null;
            let m = /(^|[\s\/_.\-:])(white|black|light|dark)[\s_\-]?(pawn|knight|bishop|rook|queen|king)(?![a-z])/i.exec(s)
              || /(^|[\s\/_.\-:])(pawn|knight|bishop|rook|queen|king)[\s_\-]?(white|black)(?![a-z])/i.exec(s);
            if (m) {
              const a = m[2].toLowerCase(), b = m[3].toLowerCase();
              const cw = WORD_TYPE[a] ? b : a, tw = WORD_TYPE[a] ? a : b;
              const white = cw === 'white' || cw === 'light';
              return white ? WORD_TYPE[tw].toUpperCase() : WORD_TYPE[tw];
            }
            m = /Chess_([kqrbnp])([ld])t\d*/i.exec(s);
            if (m) return m[2].toLowerCase() === 'l' ? m[1].toUpperCase() : m[1].toLowerCase();
            m = /(^|[\s\/_.\-:])([wb])[\s_\-]?([pnbrqk])(?![a-z])/i.exec(s);
            if (m && (m[2] === m[2].toLowerCase() || m[3] === m[3].toUpperCase() || /^[WB][PNBRQK]$/.test(m[2] + m[3]))) {
              return m[2].toLowerCase() === 'w' ? m[3].toUpperCase() : m[3].toLowerCase();
            }
            m = /^[\s]*([pnbrqkPNBRQK])[\s]*$/.exec(s);
            if (m) return m[1];
            return null;
          }

          function pieceOfElement(el) {
            const attrs = ['data-piece','data-pc','data-figure','data-chess-piece','data-role','aria-label','alt','title'];
            for (const a of attrs) {
              const v = el.getAttribute && el.getAttribute(a);
              const p = v ? pieceFromText(v) : null;
              if (p) return p;
            }
            let cls = typeof el.className === 'string' ? el.className : (el.className && el.className.baseVal) || '';
            if (cls) {
              for (const tok of cls.split(/\s+/)) {
                const p = pieceFromText(tok);
                if (p && tok.length > 1) return p;
              }
            }
            const src = el.currentSrc || (el.getAttribute && (el.getAttribute('src') || el.getAttribute('href')));
            if (src) {
              const file = String(src).split('?')[0].split('#')[0].split('/').slice(-2).join('/');
              const p = pieceFromText(file);
              if (p) return p;
            }
            const txt = el.children && el.children.length === 0 ? (el.textContent || '').trim() : '';
            if (txt.length === 1 && GLYPHS[txt]) return GLYPHS[txt];
            return null;
          }

          const genericState = { container: null, flipMemory: null };
          function squareish(r) { return r && r.width >= 120 && Math.abs(r.width - r.height) <= Math.max(8, r.width * 0.05); }

          function readGeneric() {
            const root = (genericState.container && genericState.container.isConnected) ? genericState.container : document;
            let list;
            try { list = root.querySelectorAll(PIECE_SELECTOR); } catch (e) { return null; }
            const cands = [];
            let looked = 0;
            for (const el of list) {
              if (++looked > 450) break;
              const r = el.getBoundingClientRect();
              if (r.width < 12 || r.height < 12 || r.width > 260 || r.height > 260) continue;
              const ratio = r.width / r.height;
              if (ratio < 0.6 || ratio > 1.6 || r.bottom <= 0 || r.right <= 0) continue;
              const pc = pieceOfElement(el);
              if (pc) cands.push({ el, rect: r, pc });
            }
            if (cands.length < 4) { genericState.container = null; return null; }
            let container = (genericState.container && genericState.container.isConnected) ? genericState.container : null;
            if (!container) {
              const score = new Map();
              for (const c of cands) {
                let a = c.el.parentElement, d = 0;
                while (a && d < 8) {
                  const r = a.getBoundingClientRect();
                  if (squareish(r) && r.width <= 1400) score.set(a, (score.get(a) || 0) + 1);
                  a = a.parentElement; d++;
                }
              }
              let best = null, bc = 0;
              for (const [el, n] of score) {
                if (n > bc || (n === bc && best && el.getBoundingClientRect().width < best.getBoundingClientRect().width)) {
                  best = el; bc = n;
                }
              }
              container = bc >= 2 ? best : null;
            }
            if (!container) return null;
            const rect = container.getBoundingClientRect();
            if (!squareish(rect)) { genericState.container = null; return null; }
            genericState.container = container;
            const cell = rect.width / 8;
            const grid = new Array(64).fill(null);
            let count = 0, wSum = 0, wN = 0, bSum = 0, bN = 0;
            for (const c of cands) {
              if (!container.contains(c.el)) continue;
              const cx = c.rect.left + c.rect.width / 2, cy = c.rect.top + c.rect.height / 2;
              const col = Math.floor((cx - rect.left) / cell), row = Math.floor((cy - rect.top) / cell);
              if (col < 0 || col > 7 || row < 0 || row > 7) continue;
              const dx = (cx - rect.left) / cell - col - 0.5, dy = (cy - rect.top) / cell - row - 0.5;
              if (Math.abs(dx) > 0.3 || Math.abs(dy) > 0.3) return null;
              const at = row * 8 + col;
              if (grid[at] && grid[at] !== c.pc) return null;
              if (!grid[at]) {
                grid[at] = c.pc; count++;
                if (c.pc === c.pc.toUpperCase()) { wSum += row; wN++; } else { bSum += row; bN++; }
              }
            }
            if (count < 2) return null;
            let flipped = genericState.flipMemory === null ? false : genericState.flipMemory;
            if (wN && bN) {
              const diff = wSum / wN - bSum / bN;
              if (Math.abs(diff) >= 1.0 || genericState.flipMemory === null) {
                genericState.flipMemory = diff < 0;
              }
              flipped = genericState.flipMemory;
            }
            const board = new Array(64).fill('.');
            for (let at = 0; at < 64; at++) if (grid[at]) board[flipped ? 63 - at : at] = grid[at];
            return { board, last: [], bottom: flipped ? 'b' : 'w', flipped, el: container, kind: 'generic' };
          }

          function readBoard() {
            const h = location.hostname || '';
            try {
              let rd = null;
              if (h.endsWith('chess.com')) rd = readChessCom();
              else if (h.endsWith('lichess.org')) rd = readLichess();
              if (rd) return rd;
              return readGeneric();
            } catch (e) { return null; }
          }

          // Lightweight SVG Overlay (repositioned on scroll/resize/poll, never spinning at 60fps)
          const SVGNS = 'http://www.w3.org/2000/svg';
          const host = document.createElement('div');
          host.style.cssText = 'position:fixed;left:0;top:0;width:0;height:0;pointer-events:none;z-index:2147483000;';
          const svg = document.createElementNS(SVGNS, 'svg');
          svg.setAttribute('viewBox', '0 0 8 8');
          svg.style.cssText = 'position:absolute;left:0;top:0;width:100%;height:100%;overflow:visible;pointer-events:none;';
          host.appendChild(svg);

          let ovState = null;
          let lastBoardEl = null;
          let lastFlipped = false;
          let stopped = false;
          let pollTimer = 0;

          function mk(name, attrs) {
            const e = document.createElementNS(SVGNS, name);
            for (const k of Object.keys(attrs)) e.setAttribute(k, attrs[k]);
            return e;
          }

          function drawOverlay() {
            while (svg.firstChild) svg.removeChild(svg.firstChild);
            if (!ovState) return;
            const cell = (i, fl) => [fl ? 7 - fileOf(i) : fileOf(i), fl ? rankOf(i) : 7 - rankOf(i)];
            const [fx, fy] = cell(ovState.from, ovState.flipped);
            const [tx, ty] = cell(ovState.to, ovState.flipped);
            const blue = '#1e88e5';
            for (const [x, y] of [[fx, fy], [tx, ty]]) {
              svg.appendChild(mk('rect', { x: x + 0.04, y: y + 0.04, width: 0.92, height: 0.92, fill: 'rgba(30,136,229,0.28)', stroke: blue, 'stroke-width': 0.07, rx: 0.06 }));
            }
            const x1 = fx + 0.5, y1 = fy + 0.5, x2 = tx + 0.5, y2 = ty + 0.5;
            const len = Math.hypot(x2 - x1, y2 - y1) || 1;
            const ux = (x2 - x1) / len, uy = (y2 - y1) / len;
            const head = 0.34, back = 0.42;
            const ex = x2 - ux * back, ey = y2 - uy * back;
            svg.appendChild(mk('line', { x1: x1 + ux * 0.28, y1: y1 + uy * 0.28, x2: ex, y2: ey, stroke: blue, 'stroke-width': 0.17, 'stroke-linecap': 'round', opacity: 0.92 }));
            const px = -uy, py = ux;
            svg.appendChild(mk('polygon', { points: [x2 - ux * 0.08, y2 - uy * 0.08, ex + px * head, ey + py * head, ex - px * head, ey - py * head].join(','), fill: blue, opacity: 0.96 }));
          }

          function placeOverlay() {
            if (!ovState || !ovState.el || !ovState.el.isConnected) {
              host.style.width = host.style.height = '0';
              return;
            }
            const r = ovState.el.getBoundingClientRect();
            host.style.left = r.left + 'px';
            host.style.top = r.top + 'px';
            host.style.width = r.width + 'px';
            host.style.height = r.height + 'px';
          }

          window.addEventListener('scroll', placeOverlay, { passive: true });
          window.addEventListener('resize', placeOverlay, { passive: true });
          window.addEventListener('pagehide', function() {
            stopped = true;
            if (pollTimer) clearTimeout(pollTimer);
          });

          window.__chessHelperShowMove = function(fromIdx, toIdx) {
            if (stopped || !lastBoardEl || !lastBoardEl.isConnected) return;
            ovState = { el: lastBoardEl, flipped: lastFlipped, from: fromIdx, to: toIdx };
            if (!host.isConnected && document.documentElement) document.documentElement.appendChild(host);
            drawOverlay();
            placeOverlay();
          };

          window.__chessHelperClearOverlay = function() {
            ovState = null;
            drawOverlay();
            placeOverlay();
          };

          let stableSig = '', stableCount = 0, sentSig = '', lostSince = 0, hadBoard = false;

          function tick() {
            if (stopped) return;
            try {
              if (!document.hidden) {
                const rd = readBoard();
                if (!rd) {
                  if (hadBoard) {
                    if (!lostSince) lostSince = Date.now();
                    if (Date.now() - lostSince > 1500) window.__chessHelperClearOverlay();
                    if (Date.now() - lostSince > 4500 && sentSig !== '') {
                      sentSig = '';
                      if (window.AndroidChessHelper) window.AndroidChessHelper.onBoardLost();
                    }
                  }
                } else {
                  hadBoard = true;
                  lostSince = 0;
                  lastBoardEl = rd.el;
                  lastFlipped = rd.flipped;
                  placeOverlay();
                  const sig = rd.board.join('') + (rd.flipped ? 'f' : 'n') + (rd.last.join(','));
                  if (sig !== stableSig) {
                    stableSig = sig;
                    stableCount = 1;
                  } else {
                    stableCount++;
                  }
                  if (stableCount >= 2 && sig !== sentSig) {
                    sentSig = sig;
                    window.__chessHelperClearOverlay();
                    if (window.AndroidChessHelper) {
                      window.AndroidChessHelper.onBoardObserved(JSON.stringify({
                        board: rd.board.join(''),
                        last: rd.last,
                        bottom: rd.bottom,
                        flipped: rd.flipped,
                        kind: rd.kind
                      }));
                    }
                  }
                }
              }
            } catch (e) {}
            pollTimer = setTimeout(tick, hadBoard ? 400 : 1400);
          }

          pollTimer = setTimeout(tick, 900);
        })();
    """.trimIndent()
}
