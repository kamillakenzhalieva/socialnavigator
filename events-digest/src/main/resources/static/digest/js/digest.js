/* Дайджест мероприятий: клиентская логика покупки и кабинета организатора */
(function () {
    'use strict';

    function getCookie(name) {
        var target = name + '=';
        var parts = document.cookie ? document.cookie.split(';') : [];
        for (var i = 0; i < parts.length; i++) {
            var c = parts[i].trim();
            if (c.indexOf(target) === 0) {
                return decodeURIComponent(c.substring(target.length));
            }
        }
        return null;
    }

    function toast(message, type) {
        var box = document.getElementById('dg-toasts');
        if (!box) {
            return;
        }
        var item = document.createElement('div');
        item.className = 'dg-toast__item' + (type ? ' dg-toast__item--' + type : '');
        item.textContent = message;
        box.appendChild(item);
        setTimeout(function () {
            item.remove();
        }, 5000);
    }

    function request(url, options) {
        var opts = options || {};
        opts.credentials = 'same-origin';
        opts.headers = Object.assign({ 'Accept': 'application/json' }, opts.headers || {});
        var csrf = getCookie('DIGEST-XSRF-TOKEN');
        if (csrf && opts.method && opts.method !== 'GET') {
            opts.headers['X-XSRF-TOKEN'] = csrf;
        }
        return fetch(url, opts).then(function (response) {
            return response.text().then(function (text) {
                var data = null;
                if (text) {
                    try { data = JSON.parse(text); } catch (e) { data = null; }
                }
                if (!response.ok) {
                    var msg = data && data.message ? data.message : ('Ошибка ' + response.status);
                    throw new Error(msg);
                }
                return data;
            });
        });
    }

    function apiPost(url, body) {
        return request(url, {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: body === undefined ? null : JSON.stringify(body)
        });
    }

    function apiGet(url) {
        return request(url, { method: 'GET' });
    }

    function money(value) {
        var num = Number(value || 0);
        var fixed = num.toFixed(2);
        var parts = fixed.split('.');
        var intPart = parts[0].replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
        return intPart + ',' + parts[1] + ' ₽';
    }

    function escapeHtml(text) {
        return String(text == null ? '' : text)
            .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
    }

    window.dgDigest = { toast: toast, apiPost: apiPost, apiGet: apiGet, money: money, escapeHtml: escapeHtml };

    document.addEventListener('DOMContentLoaded', function () {
        if (document.getElementById('buy-panel')) {
            initEventPage();
        }
        if (document.getElementById('create-panel')) {
            initOrganizerPage();
        }
        var checkinBtn = document.getElementById('checkin-btn');
        if (checkinBtn && !document.getElementById('create-panel') && checkinBtn.hasAttribute('data-code')) {
            initCheckinPage();
        }
    });

    function initEventPage() {
        var types = Array.prototype.slice.call(document.querySelectorAll('.dg-ticket-type'));
        var qtyInput = document.getElementById('qty');
        var unitEl = document.getElementById('calc-unit');
        var qtyEl = document.getElementById('calc-qty');
        var totalEl = document.getElementById('calc-total');
        var buyBtn = document.getElementById('buy-btn');
        var paySection = document.getElementById('pay-section');
        var payTotal = document.getElementById('pay-total');
        var payBtn = document.getElementById('pay-btn');
        var selected = null;
        var currentOrderId = null;

        function selectType(el) {
            if (el.classList.contains('is-disabled')) {
                return;
            }
            types.forEach(function (t) { t.classList.remove('is-selected'); });
            el.classList.add('is-selected');
            selected = el;
            if (qtyInput) {
                qtyInput.max = Math.min(5, Number(el.getAttribute('data-max') || '1'), Number(el.getAttribute('data-remaining') || '1'));
                var remaining = parseInt(el.getAttribute('data-remaining') || '1', 10);
                if (parseInt(qtyInput.value, 10) > remaining) {
                    qtyInput.value = remaining;
                }
            }
            recalc();
        }

        function recalc() {
            if (!selected) {
                if (unitEl) unitEl.textContent = '—';
                if (totalEl) totalEl.textContent = '—';
                return;
            }
            var price = parseFloat(selected.getAttribute('data-price') || '0');
            var isFree = selected.getAttribute('data-free') === 'true';
            var qty = Math.max(1, parseInt((qtyInput && qtyInput.value) || '1', 10));
            if (qtyEl) qtyEl.textContent = qty;
            if (unitEl) unitEl.textContent = isFree ? 'Бесплатно' : money(price);
            if (totalEl) totalEl.textContent = isFree ? 'Бесплатно' : money(price * qty);
        }

        types.forEach(function (el) {
            el.addEventListener('click', function () { selectType(el); });
        });
        if (qtyInput) {
            qtyInput.addEventListener('input', recalc);
        }
        for (var i = 0; i < types.length; i++) {
            if (!types[i].classList.contains('is-disabled')) {
                selectType(types[i]);
                break;
            }
        }

        var dialog = document.getElementById('checkout');
        var form = document.getElementById('checkout-form');
        var modalQty = document.getElementById('checkout-qty');
        var submit = document.getElementById('checkout-submit');
        var orderId = null, key = null, busy = false;
        function updateModal() {
            var max = Math.min(5, Number(selected.dataset.max), Number(selected.dataset.remaining));
            modalQty.max = max;
            modalQty.value = Math.max(1, Math.min(max, Number(modalQty.value) || 1));
            var free = selected.dataset.free === 'true';
            document.getElementById('checkout-payment').hidden = free;
            document.getElementById('checkout-total').textContent = free ? 'Бесплатно' : money(Number(selected.dataset.price) * Number(modalQty.value));
            submit.textContent = free ? 'Оформить билет' : 'Оплатить и оформить';
        }
        if (buyBtn && dialog) {
            buyBtn.addEventListener('click', function () {
                if (!selected) { toast('Выберите тип билета', 'error'); return; }
                modalQty.value = qtyInput.value; updateModal();
                key = 'evt-' + Date.now() + '-' + Math.random().toString(36).slice(2);
                dialog.showModal();
            });
            modalQty.addEventListener('input', updateModal);
            document.getElementById('checkout-cancel').addEventListener('click', function () { if (!busy) dialog.close(); });
            document.getElementById('checkout-close').addEventListener('click', function () { window.location.reload(); });
            dialog.addEventListener('cancel', function (e) { if (busy) e.preventDefault(); });
            dialog.addEventListener('close', function () { if (!document.getElementById('checkout-success').hidden) window.location.reload(); });
            form.addEventListener('submit', function (e) {
                e.preventDefault(); if (busy) return;
                busy = true; submit.disabled = true;
                document.getElementById('checkout-loading').hidden = false;
                document.getElementById('checkout-error').textContent = '';
                var buyer = document.getElementById('buyer-name').value;
                var pending = orderId ? Promise.resolve({id: orderId, status: 'PENDING'}) : apiPost('/api/digest/orders', {
                    eventId: Number(buyBtn.dataset.eventId), ticketTypeId: Number(selected.dataset.id),
                    quantity: Number(modalQty.value), idempotencyKey: key
                });
                Promise.all([pending, new Promise(function (resolve) { setTimeout(resolve, 700); })]).then(function (results) {
                    var order = results[0]; orderId = order.id;
                    if (order.status === 'FREE' || order.status === 'PAID') return order;
                    return apiPost('/api/digest/orders/' + order.id + '/pay', null);
                }).then(function (order) {
                    form.hidden = true;
                    var summary = document.getElementById('checkout-summary');
                    summary.textContent = [order.eventTitle, order.startsAt ? new Date(order.startsAt).toLocaleString('ru-RU') : '', order.venueName || 'Место уточняется', buyer, order.quantity + ' бил.', money(order.total)].join(' · ');
                    var codes = document.getElementById('checkout-codes'); codes.textContent = '';
                    order.tickets.forEach(function (ticket) {
                        var item = document.createElement('div'); var code = document.createElement('strong');
                        code.textContent = ticket.code; item.appendChild(code);
                        var qr = document.createElement('img'); qr.width = 120; qr.alt = 'QR-код билета'; qr.src = '/api/digest/tickets/' + encodeURIComponent(ticket.code) + '/qr.png'; item.appendChild(qr); codes.appendChild(item);
                    });
                    document.getElementById('checkout-success').hidden = false;
                }).catch(function (err) { document.getElementById('checkout-error').textContent = err.message; submit.disabled = false; })
                  .finally(function () { busy = false; document.getElementById('checkout-loading').hidden = true; });
            });
        }
    }

    function initOrganizerPage() {
        var toggle = document.getElementById('toggle-create');
        var panel = document.getElementById('create-panel');
        var cancel = document.getElementById('cancel-create');
        var form = document.getElementById('event-form');

        if (toggle && panel) {
            toggle.addEventListener('click', function () { panel.classList.toggle('dg-hidden'); });
        }
        if (cancel && panel) {
            cancel.addEventListener('click', function () { panel.classList.add('dg-hidden'); });
        }
        if (form) {
            form.addEventListener('submit', function (e) {
                e.preventDefault();
                apiPost('/api/digest/organizer/events', formToJson(form))
                    .then(function () {
                        toast('Мероприятие создано', 'success');
                        window.location.reload();
                    })
                    .catch(function (err) { toast(err.message, 'error'); });
            });
        }

        Array.prototype.forEach.call(document.querySelectorAll('[data-action]'), function (btn) {
            btn.addEventListener('click', function () {
                var id = btn.getAttribute('data-id');
                var action = btn.getAttribute('data-action');
                if (action === 'publish') {
                    apiPost('/api/digest/organizer/events/' + id + '/publish', null)
                        .then(function () { toast('Мероприятие опубликовано', 'success'); window.location.reload(); })
                        .catch(function (err) { toast(err.message, 'error'); });
                } else if (action === 'cancel') {
                    if (!window.confirm('Отменить мероприятие?')) {
                        return;
                    }
                    apiPost('/api/digest/organizer/events/' + id + '/cancel', null)
                        .then(function () { toast('Мероприятие отменено', 'success'); window.location.reload(); })
                        .catch(function (err) { toast(err.message, 'error'); });
                } else if (action === 'participants') {
                    loadParticipants(id);
                }
            });
        });

        var checkinBtn = document.getElementById('checkin-btn');
        var checkinCode = document.getElementById('checkin-code');
        if (checkinBtn && checkinCode) {
            checkinBtn.addEventListener('click', function () {
                var code = checkinCode.value.trim();
                if (!code) {
                    toast('Введите код билета', 'error');
                    return;
                }
                doCheckIn(code, function (ticket) {
                    var result = document.getElementById('checkin-result');
                    if (result) {
                        result.innerHTML = '<div class="dg-notice dg-notice--info">Приход отмечен: <strong>' +
                            escapeHtml(ticket.eventTitle) + '</strong>, билет <span class="dg-eticket__code">' +
                            escapeHtml(ticket.code) + '</span></div>';
                    }
                    checkinCode.value = '';
                });
            });
        }
    }

    function loadParticipants(eventId) {
        var container = document.querySelector('.js-participants[data-id="' + eventId + '"]');
        if (!container) {
            return;
        }
        container.classList.remove('dg-hidden');
        container.innerHTML = '<div class="dg-muted">Загрузка…</div>';
        apiGet('/api/digest/organizer/events/' + eventId + '/participants').then(function (list) {
            if (!list || list.length === 0) {
                container.innerHTML = '<div class="dg-muted">Проданных билетов пока нет.</div>';
                return;
            }
            var rows = list.map(function (t) {
                return '<tr><td>' + escapeHtml(t.holderName || '—') + '</td>' +
                    '<td><span class="dg-eticket__code">' + escapeHtml(t.code) + '</span></td>' +
                    '<td>' + escapeHtml(t.statusLabel) + '</td>' +
                    '<td>' + (t.checkedInAt ? 'отмечен' : '—') + '</td></tr>';
            }).join('');
            container.innerHTML = '<table class="dg-table"><thead><tr>' +
                '<th>Участник</th><th>Код билета</th><th>Статус</th><th>Приход</th>' +
                '</tr></thead><tbody>' + rows + '</tbody></table>';
        }).catch(function (err) {
            container.innerHTML = '<div class="dg-muted">' + escapeHtml(err.message) + '</div>';
        });
    }

    function doCheckIn(code, onSuccess) {
        apiPost('/api/digest/organizer/tickets/' + encodeURIComponent(code) + '/check-in', null)
            .then(function (ticket) {
                toast('Приход отмечен', 'success');
                if (onSuccess) {
                    onSuccess(ticket);
                }
            })
            .catch(function (err) { toast(err.message, 'error'); });
    }

    function initCheckinPage() {
        var btn = document.getElementById('checkin-btn');
        var code = btn.getAttribute('data-code');
        btn.addEventListener('click', function () {
            btn.disabled = true;
            doCheckIn(code, function () {
                setTimeout(function () { window.location.reload(); }, 700);
            });
        });
    }

    function formToJson(form) {
        var data = {};
        new FormData(form).forEach(function (value, key) {
            if (value === '') {
                return;
            }
            data[key] = value;
        });
        if (data.markerId) {
            data.markerId = parseInt(data.markerId, 10);
        } else {
            delete data.markerId;
        }
        if (data.price !== undefined) {
            data.price = parseFloat(data.price);
        }
        if (data.capacity !== undefined) {
            data.capacity = parseInt(data.capacity, 10);
        }
        if (data.maxPerOrder !== undefined) {
            data.maxPerOrder = parseInt(data.maxPerOrder, 10);
        }
        return data;
    }
})();
