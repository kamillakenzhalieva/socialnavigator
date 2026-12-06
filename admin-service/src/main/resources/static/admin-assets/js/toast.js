/* Единые уведомления сайта: всегда СВЕРХУ экрана, в стиле сайта (белое с синим), без разноцветья.
   Использование:  Toast.show('Текст', 'success' | 'error')
   Серверные сообщения: <div class="toast-source" data-type="success" hidden>Текст</div> — покажутся при загрузке страницы. */
(function () {
    var ICON = { success: '/admin-assets/images/icons/check-w.png', error: '/admin-assets/images/icons/info-w.png' };

    function stack() {
        var s = document.getElementById('toast-stack');
        if (!s) { s = document.createElement('div'); s.id = 'toast-stack'; s.className = 'toast-stack'; document.body.appendChild(s); }
        return s;
    }

    function close(el) {
        if (!el || el.classList.contains('out')) return;
        el.classList.add('out');
        setTimeout(function () { if (el.parentNode) el.parentNode.removeChild(el); }, 260);
    }

    function show(message, type, ms) {
        if (!message) return;
        type = type === 'error' ? 'error' : 'success';
        ms = ms || 6000;
        var el = document.createElement('div');
        el.className = 'toast toast-' + type;
        el.style.setProperty('--toast-ms', ms + 'ms');
        el.setAttribute('role', type === 'error' ? 'alert' : 'status');

        var ico = document.createElement('span'); ico.className = 'toast-ico';
        var img = document.createElement('img'); img.src = ICON[type]; img.alt = '';
        ico.appendChild(img);

        var text = document.createElement('span'); text.className = 'toast-text'; text.textContent = message;

        var x = document.createElement('button'); x.type = 'button'; x.className = 'toast-x'; x.setAttribute('aria-label', 'Закрыть'); x.textContent = '×';
        x.addEventListener('click', function () { close(el); });

        el.appendChild(ico); el.appendChild(text); el.appendChild(x);
        stack().appendChild(el);
        setTimeout(function () { close(el); }, ms);
    }

    window.Toast = { show: show };

    document.addEventListener('DOMContentLoaded', function () {
        document.querySelectorAll('.toast-source').forEach(function (n) {
            show(n.textContent.trim(), n.getAttribute('data-type'), 9000);
        });
    });
})();
