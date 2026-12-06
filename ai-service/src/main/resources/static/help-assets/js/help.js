/* Страница «Помощь»: вкладки, вопросы-ответы (аккордеон), чат-бот с историей, окно «Связаться». */
(function () {
    'use strict';
    var $ = function (s, r) { return (r || document).querySelector(s); };
    var $$ = function (s, r) { return Array.prototype.slice.call((r || document).querySelectorAll(s)); };
    var LOGGED = document.body.dataset.loggedIn === 'true';

    function toast(msg, type) { if (window.Toast) window.Toast.show(msg, type || 'error'); }

    /* ---------------- ключ гостя (чаты гостя привязаны к браузеру) ---------------- */
    function guestKey() {
        var k = null;
        try { k = localStorage.getItem('nav_guest_key'); } catch (e) { }
        if (!k || !/^[A-Za-z0-9-]{16,64}$/.test(k)) {
            k = (window.crypto && crypto.randomUUID) ? crypto.randomUUID()
                : (Date.now().toString(16) + Math.random().toString(16).slice(2) + '0000000000000000').slice(0, 32);
            try { localStorage.setItem('nav_guest_key', k); } catch (e) { }
        }
        return k;
    }

    function api(method, url, body) {
        var headers = { 'X-Guest-Key': guestKey() };
        var meta = $('meta[name="_csrf"]');
        if (meta && meta.content) { headers['X-CSRF-TOKEN'] = meta.content; headers['X-XSRF-TOKEN'] = meta.content; }
        var opt = { method: method, credentials: 'include', headers: headers };
        if (body) { headers['Content-Type'] = 'application/json'; opt.body = JSON.stringify(body); }
        return fetch(url, opt).then(function (r) {
            if (r.status === 401) { requireLogin(); return { ok: false, status: 401, data: {} }; }
            return r.json().catch(function () { return {}; }).then(function (data) { return { ok: r.ok, status: r.status, data: data }; });
        }).catch(function () { return { ok: false, status: 0, data: {} }; });
    }

    /* ---------------- вкладки со скользящей кнопкой ---------------- */
    var tabsEl = $('#tabs'), pill = $('#hseg-pill');
    var TABS = ['faq', 'bot', 'contact'];
    var botOpened = false;

    function movePill() {
        var a = $('.hseg-btn.active', tabsEl);
        if (!a) return;
        pill.style.width = a.offsetWidth + 'px';
        pill.style.transform = 'translateX(' + a.offsetLeft + 'px)';
    }
    function requireLogin() {
        // Чат-бот и «Связаться» — только для вошедших пользователей
        window.location.href = '/login?redirect=' + encodeURIComponent('/help' + (location.hash || '#bot'));
    }
    function setTab(t, keepHash) {
        if ((t === 'bot' || t === 'contact') && !LOGGED) {
            requireLogin();
            return;
        }
        $$('.hseg-btn', tabsEl).forEach(function (b) { b.classList.toggle('active', b.dataset.tab === t); });
        $$('.hpanel').forEach(function (p) { p.classList.toggle('active', p.id === 'tab-' + t); });
        if (!keepHash) history.replaceState(null, '', '#' + t);
        movePill();
        var main = document.querySelector('.help-main');
        if (main) main.classList.toggle('bot-full', t === 'bot');
        if (t === 'bot' && !botOpened) { botOpened = true; refreshHistory(); }
    }
    tabsEl.addEventListener('click', function (e) {
        var b = e.target.closest('.hseg-btn');
        if (b) setTab(b.dataset.tab);
    });
    window.addEventListener('resize', movePill);
    window.addEventListener('load', movePill);
    var start = (location.hash || '').replace('#', '');
    setTab(TABS.indexOf(start) >= 0 ? start : 'faq', true);

    /* ---------------- вопросы и ответы ---------------- */
    $$('.faq-q').forEach(function (btn) {
        btn.addEventListener('click', function () {
            var item = btn.closest('.faq-item');
            var open = !item.classList.contains('open');
            $$('.faq-item.open').forEach(function (o) {
                o.classList.remove('open');
                $('.faq-a', o).style.maxHeight = '0';
            });
            if (open) {
                item.classList.add('open');
                var a = $('.faq-a', item);
                a.style.maxHeight = a.scrollHeight + 'px';
            }
        });
    });

    /* ---------------- чат-бот ---------------- */
    var messagesEl = $('#chat-messages'), input = $('#chat-input'), sendBtn = $('#chat-send');
    var listEl = $('#chat-list'), welcome = $('#chat-welcome');
    var currentId = null, sending = false, deleteId = null;
    var LOGO = '/help-assets/images/logo-compass.png';

    function el(tag, cls, text) {
        var e = document.createElement(tag);
        if (cls) e.className = cls;
        if (text != null) e.textContent = text;
        return e;
    }

    // **жирный** без innerHTML
    function inline(parent, str) {
        var parts = String(str).split(/\*\*(.+?)\*\*/g);
        parts.forEach(function (p, i) {
            if (!p) return;
            if (i % 2 === 1) parent.appendChild(el('strong', null, p));
            else parent.appendChild(document.createTextNode(p));
        });
    }

    // абзацы и списки («- пункт»)
    function rich(container, text) {
        var lines = String(text || '').split('\n'), ul = null;
        lines.forEach(function (line) {
            var m = /^\s*[-•*]\s+(.*)$/.exec(line);
            if (m) {
                if (!ul) { ul = el('ul'); container.appendChild(ul); }
                var li = el('li'); inline(li, m[1]); ul.appendChild(li);
            } else {
                ul = null;
                if (line.trim() === '') return;
                var p = el('p'); inline(p, line.trim()); container.appendChild(p);
            }
        });
    }

    function addMessage(role, text, sources) {
        hideWelcome();
        var row = el('div', 'msg msg-' + role);
        if (role === 'bot') { var ava = el('img', 'bot-ava'); ava.src = LOGO; ava.alt = ''; row.appendChild(ava); }
        var bubble = el('div', 'bubble');
        if (role === 'bot') rich(bubble, text); else bubble.textContent = text;
        if (role === 'bot' && sources && sources.length) {
            var box = el('div', 'sources');
            box.appendChild(el('span', 'src-label', 'Источники'));
            sources.slice(0, 2).forEach(function (s) {
                var action = s.action || (s.type === 'contact' ? 'contact' : (s.type === 'faq' ? 'faq' : (s.type === 'map' ? 'map' : null)));
                var label = s.title || (action === 'contact' ? 'Связаться' : (action === 'map' ? 'Карта' : 'Вопросы и ответы'));
                var chip = el('button', 'src-chip', label);
                chip.type = 'button';
                if (action) {
                    chip.classList.add('src-chip--link');
                    chip.addEventListener('click', function (ev) {
                        ev.preventDefault();
                        ev.stopPropagation();
                        if (action === 'contact') {
                            setTab('contact');
                            setTimeout(function () {
                                var b = document.getElementById('btn-contact');
                                if (b) b.click();
                            }, 80);
                        } else if (action === 'map') {
                            window.location.href = s.payload || '/';
                        } else if (action === 'faq') {
                            setTab('faq');
                            setTimeout(function () { openFaqByQuestion(s.payload || s.title); }, 80);
                        }
                    });
                }
                box.appendChild(chip);
            });
            bubble.appendChild(box);
        }
        row.appendChild(bubble);
        messagesEl.appendChild(row);
        messagesEl.scrollTop = messagesEl.scrollHeight;
        return row;
    }

    function openFaqByQuestion(q) {
        if (!q) return;
        var norm = String(q).toLowerCase().replace(/\s+/g, ' ').trim();
        var items = document.querySelectorAll('.faq-item');
        items.forEach(function (item) {
            var btn = item.querySelector('.faq-q');
            if (!btn) return;
            var t = btn.textContent.toLowerCase().replace(/\s+/g, ' ').trim();
            var match = t.indexOf(norm) !== -1 || norm.indexOf(t) !== -1 || t === norm;
            var a = item.querySelector('.faq-a');
            if (match) {
                item.classList.add('open');
                if (a) a.style.maxHeight = a.scrollHeight + 'px';
                try { item.scrollIntoView({ behavior: 'smooth', block: 'center' }); } catch (e) {}
            } else {
                item.classList.remove('open');
                if (a) a.style.maxHeight = '0';
            }
        });
    }

    function addTyping() {
        hideWelcome();
        var row = el('div', 'msg msg-bot');
        var ava = el('img', 'bot-ava'); ava.src = LOGO; ava.alt = ''; row.appendChild(ava);
        var bubble = el('div', 'bubble'), t = el('div', 'typing');
        t.appendChild(el('i')); t.appendChild(el('i')); t.appendChild(el('i'));
        bubble.appendChild(t); row.appendChild(bubble);
        messagesEl.appendChild(row);
        messagesEl.scrollTop = messagesEl.scrollHeight;
        return row;
    }

    function hideWelcome() { if (welcome) welcome.style.display = 'none'; }
    function showWelcome() { if (welcome) welcome.style.display = ''; }

    function resetChat() {
        currentId = null;
        $$('.msg', messagesEl).forEach(function (m) { m.remove(); });
        showWelcome();
        markActive();
        input.focus();
    }

    function send(text) {
        text = (text || '').trim();
        if (!text || sending) return;
        sending = true; sendBtn.disabled = true;
        addMessage('user', text);
        input.value = ''; autosize();
        var typing = addTyping();
        api('POST', '/api/bot/ask', { conversationId: currentId, message: text }).then(function (r) {
            typing.remove();
            if (r.ok) {
                currentId = r.data.conversationId;
                addMessage('bot', r.data.answer, r.data.sources);
                refreshHistory();
            } else {
                toast(r.data && r.data.error ? r.data.error
                    : (r.status === 0 ? 'Нет связи с сервером. Проверьте интернет и попробуйте снова.'
                        : 'Не удалось получить ответ. Попробуйте ещё раз.'), 'error');
            }
        }).then(function () { sending = false; sendBtn.disabled = false; input.focus(); });
    }

    $('#chat-form').addEventListener('submit', function (e) { e.preventDefault(); send(input.value); });
    input.addEventListener('keydown', function (e) {
        if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); send(input.value); }
    });
    function autosize() { input.style.height = 'auto'; input.style.height = Math.min(input.scrollHeight, 130) + 'px'; }
    input.addEventListener('input', autosize);
    $$('.chip-q').forEach(function (c) { c.addEventListener('click', function () { send(c.dataset.q); }); });
    $('#chat-new').addEventListener('click', resetChat);

    /* ---------------- история чатов ---------------- */
    function fmtDate(iso) {
        var d = new Date(iso);
        if (isNaN(d)) return '';
        var p = function (n) { return (n < 10 ? '0' : '') + n; };
        return p(d.getDate()) + '.' + p(d.getMonth() + 1) + ' ' + p(d.getHours()) + ':' + p(d.getMinutes());
    }

    function markActive() {
        $$('.hist-item', listEl).forEach(function (i) { i.classList.toggle('active', Number(i.dataset.id) === currentId); });
    }

    function refreshHistory() {
        api('GET', '/api/bot/conversations').then(function (r) {
            listEl.textContent = '';
            if (!r.ok || !r.data.length) {
                listEl.appendChild(el('p', 'hist-empty', 'Пока нет сохранённых чатов.'));
                return;
            }
            r.data.forEach(function (c) {
                var item = el('div', 'hist-item'); item.dataset.id = c.id;
                var text = el('div', 'hist-text');
                text.appendChild(el('div', 'hist-title', c.title || 'Новый чат'));
                text.appendChild(el('div', 'hist-date', fmtDate(c.updatedAt)));
                var del = el('button', 'hist-del', '×'); del.type = 'button'; del.title = 'Удалить чат';
                del.addEventListener('click', function (e) { e.stopPropagation(); deleteId = c.id; openModal('del-modal'); });
                item.appendChild(text); item.appendChild(del);
                item.addEventListener('click', function () { openConversation(c.id); });
                listEl.appendChild(item);
            });
            markActive();
        });
    }

    function openConversation(id) {
        api('GET', '/api/bot/conversations/' + id).then(function (r) {
            if (!r.ok) { toast('Не удалось открыть чат.', 'error'); return; }
            currentId = id;
            $$('.msg', messagesEl).forEach(function (m) { m.remove(); });
            hideWelcome();
            r.data.forEach(function (m) { addMessage(m.role === 'bot' ? 'bot' : 'user', m.text, m.sources); });
            markActive();
        });
    }

    /* ---------------- окна ---------------- */
    function openModal(id) { $('#' + id).classList.add('open'); }
    function closeModal(id) { $('#' + id).classList.remove('open'); }
    ['contact-modal', 'del-modal'].forEach(function (id) {
        $('#' + id).addEventListener('click', function (e) { if (e.target.id === id) closeModal(id); });
    });
    document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape') { closeModal('contact-modal'); closeModal('del-modal'); }
    });

    $('#btn-contact').addEventListener('click', function () { if (!LOGGED) { requireLogin(); return; } openModal('contact-modal'); });
    $('#contact-close').addEventListener('click', function () { closeModal('contact-modal'); });
    $('#contact-copy').addEventListener('click', function () {
        var phone = $('.m-phone').textContent.trim();
        if (navigator.clipboard && navigator.clipboard.writeText) {
            navigator.clipboard.writeText(phone).then(function () { toast('Номер скопирован', 'success'); },
                function () { toast('Не удалось скопировать: выделите номер вручную', 'error'); });
        } else { toast('Не удалось скопировать: выделите номер вручную', 'error'); }
    });

    $('#del-cancel').addEventListener('click', function () { closeModal('del-modal'); });
    $('#del-ok').addEventListener('click', function () {
        var id = deleteId; closeModal('del-modal');
        if (!id) return;
        api('DELETE', '/api/bot/conversations/' + id).then(function (r) {
            if (!r.ok) { toast('Не удалось удалить чат.', 'error'); return; }
            if (id === currentId) resetChat();
            refreshHistory();
            toast('Чат удалён', 'success');
        });
    });
})();
