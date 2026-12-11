/**
 * [M2] Customer Screen C2: Online Table Reservation & Pre-Order Cart (Task 18, <195 lines).
 * Enforces Vietnam (Asia/Ho_Chi_Minh) >= 1h future slot lock, mode radio cards, and sold-out cart highlight.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, money = UI.money, toast = UI.toast;

    var SLOTS = [
        '10:00', '10:30', '11:00', '11:30', '12:00', '12:30', '13:00', '13:30',
        '14:00', '14:30', '15:00', '15:30', '16:00', '16:30', '17:00', '17:30',
        '18:00', '18:30', '19:00', '19:30', '20:00', '20:30', '21:00', '21:30'
    ];

    function nowInVietnam() {
        var parts = new Intl.DateTimeFormat('en-CA', {
            timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit',
            hour: '2-digit', minute: '2-digit', hour12: false
        }).formatToParts(new Date());
        var m = {};
        parts.forEach(function (p) { m[p.type] = p.value; });
        var hr = Number(m.hour === '24' ? 0 : m.hour);
        return { date: m.year + '-' + m.month + '-' + m.day, minutes: hr * 60 + Number(m.minute) };
    }

    function addDaysIso(isoDate, days) {
        var p = isoDate.split('-').map(Number);
        return new Date(Date.UTC(p[0], p[1] - 1, p[2] + days)).toISOString().slice(0, 10);
    }
    function slotToMinutes(slot) { var p = slot.split(':').map(Number); return p[0] * 60 + p[1]; }
    function isSlotAllowed(selectedDate, slot, vnNow) {
        return selectedDate < vnNow.date ? false : (selectedDate > vnNow.date ? true : slotToMinutes(slot) >= vnNow.minutes + 62);
    }

    function renderBook(container, ctx) {
        var vn = nowInVietnam();
        var defaultDate = isSlotAllowed(vn.date, '21:30', vn) ? vn.date : addDaysIso(vn.date, 1);
        var state = {
            date: defaultDate,
            slot: null,
            guests: 2,
            notes: '',
            mode: ctx.cartCount() > 0 ? 'preorder' : 'table_only'
        };

        for (var i = 0; i < SLOTS.length; i++) {
            if (isSlotAllowed(state.date, SLOTS[i], vn)) { state.slot = SLOTS[i]; break; }
        }

        var alertBox = h('div', {});
        var slotsBox = h('div', { class: 'slot-grid', role: 'group', 'aria-labelledby': 'bk-slot-lbl' });
        var guestsPills = h('div', { class: 'pill-strip', role: 'group', 'aria-label': 'Quick party size presets', style: 'margin-bottom:8px;' });
        var summaryBox = h('div', {});

        var dateIn = h('input', {
            id: 'bk-date', type: 'date', min: vn.date, value: state.date, required: true,
            onchange: function () {
                vn = nowInVietnam();
                state.date = dateIn.value;
                if (!state.slot || !isSlotAllowed(state.date, state.slot, vn)) {
                    state.slot = SLOTS.filter(function (s) { return isSlotAllowed(state.date, s, vn); })[0] || null;
                }
                drawSlots();
            }
        });
        var guestsIn = h('input', {
            id: 'bk-guests', type: 'number', min: '1', max: '12', value: String(state.guests), required: true,
            oninput: function () { state.guests = Math.max(1, Math.min(12, Number(guestsIn.value) || 1)); drawGuestPills(); }
        });
        var notesIn = h('textarea', {
            id: 'bk-notes', rows: '3', maxlength: '500',
            placeholder: 'e.g. Baby high-chair needed, window seat, seafood allergy...',
            oninput: function () { state.notes = notesIn.value; }
        });

        function drawSlots() {
            vn = nowInVietnam();
            slotsBox.replaceChildren.apply(slotsBox, SLOTS.map(function (s) {
                var ok = isSlotAllowed(state.date, s, vn);
                return h('button', {
                    type: 'button', class: 'slot-pill tabular-nums',
                    disabled: !ok,
                    'aria-pressed': ok && state.slot === s,
                    onclick: function () { state.slot = s; drawSlots(); }
                }, s);
            }));
        }

        function drawGuestPills() {
            guestsPills.replaceChildren.apply(guestsPills, [2, 4, 6, 8, 12].map(function (n) {
                return h('button', {
                    type: 'button', class: 'ui-pill tabular-nums', 'aria-pressed': state.guests === n,
                    onclick: function () { state.guests = n; guestsIn.value = String(n); drawGuestPills(); }
                }, n + ' guests');
            }));
        }

        function submitBooking(btn) {
            alertBox.replaceChildren();
            if (!state.date || !state.slot) {
                toast('Please select a valid future date and arrival time slot.', 'error');
                return;
            }
            var sendItems = state.mode === 'preorder' ? ctx.cartItems() : [];
            btn.disabled = true;
            btn.textContent = 'Submitting reservation...';
            api('POST', '/customer/reservations', {
                reservationDateTime: state.date + 'T' + state.slot + ':00',
                guestCount: Number(guestsIn.value) || state.guests,
                specialNotes: state.notes,
                items: sendItems
            }).then(function (res) {
                if (state.mode === 'preorder') { ctx.emptyCart(); }
                toast('Reservation #RES-' + res.id + ' submitted! Waiting for restaurant confirmation.');
                window.location.hash = 'bookings';
            }).catch(function (err) {
                btn.disabled = false;
                btn.textContent = state.mode === 'preorder' && ctx.cartCount() > 0 ? 'Confirm Booking & Send Pre-Order' : 'Confirm Table Reservation';
                var match = /'([^']+)' is out of stock/i.exec(err.message || '');
                if (match) { ctx.soldOutDishName = match[1]; drawSummary(); }
                alertBox.replaceChildren(h('div', {
                    role: 'alert',
                    style: 'padding:12px;margin-bottom:14px;border-radius:var(--radius-md);background:var(--status-item-cancelled-bg);border:1px solid var(--status-item-cancelled-border);color:var(--status-item-cancelled-text);font-weight:600;font-size:14px;'
                }, err.message));
            });
        }

        function drawSummary() {
            var ids = Object.keys(ctx.cart);
            var modes = [
                ['preorder', 'Book Table with Pre-Order', 'Save waiting time — kitchen prepares your dishes upon check-in.'],
                ['table_only', 'Reserve Table Only', 'Hold your table now and order dishes when you arrive.']
            ];
            summaryBox.replaceChildren(h('div', { class: 'cust-card tabular-nums' },
                h('h2', { style: 'margin:0 0 12px;font-size:20px;' }, 'Dining Mode & Pre-Order'),
                h('div', { class: 'mode-cards', role: 'radiogroup', 'aria-label': 'Booking mode' }, modes.map(function (m) {
                    var active = state.mode === m[0];
                    return h('label', { class: 'mode-card' + (active ? ' active' : '') },
                        h('input', {
                            type: 'radio', name: 'bk-mode', value: m[0], checked: active,
                            onchange: function () { state.mode = m[0]; drawSummary(); }
                        }),
                        h('div', {}, h('strong', {}, m[1]), h('div', { class: 'text-secondary', style: 'font-size:12px;' }, m[2])));
                })),
                state.mode === 'preorder' && (ids.length
                    ? h('div', { style: 'margin-bottom:12px;' },
                        ids.map(function (id) {
                            var line = ctx.cart[id];
                            var soldOut = ctx.soldOutDishName && line.name.toLowerCase() === ctx.soldOutDishName.toLowerCase();
                            return h('div', { class: 'cart-line' + (soldOut ? ' soldout-error' : '') },
                                h('div', {},
                                    h('strong', {}, line.name),
                                    h('div', { class: 'text-secondary', style: 'font-size:12px;' }, money(line.price) + ' × ' + line.quantity),
                                    soldOut && h('div', { role: 'alert', style: 'color:var(--status-item-cancelled-text);font-size:12px;font-weight:700;' },
                                        'This dish just went out of stock — remove it to continue.')),
                                h('div', { class: 'stepper' },
                                    h('button', { type: 'button', class: 'stepper-btn', 'aria-label': 'Decrease ' + line.name, onclick: function () { ctx.changeCart(line, -1); drawSummary(); } }, '−'),
                                    h('span', { class: 'stepper-qty' }, String(line.quantity)),
                                    h('button', { type: 'button', class: 'stepper-btn', 'aria-label': 'Increase ' + line.name, onclick: function () { ctx.changeCart(line, 1); drawSummary(); } }, '+')));
                        }),
                        h('div', { style: 'display:flex;justify-content:space-between;padding-top:10px;font-size:16px;' },
                            h('span', {}, 'Pre-Order Subtotal'), h('strong', {}, money(ctx.cartTotal()))))
                    : h('p', { class: 'text-secondary' }, 'Your pre-order cart is empty. ', h('a', { href: '#menu' }, 'Select dishes from the menu'), ' or book table-only.')),
                h('button', {
                    type: 'button', class: 'btn btn-primary', style: 'width:100%;margin-top:8px;',
                    onclick: function (e) { submitBooking(e.currentTarget); }
                }, state.mode === 'preorder' && ctx.cartCount() > 0 ? 'Confirm Booking & Send Pre-Order' : 'Confirm Table Reservation')
            ));
        }

        drawSlots();
        drawGuestPills();
        drawSummary();

        container.replaceChildren(
            h('div', { class: 'cust-page-head' }, h('h1', { tabindex: '-1' }, 'Reserve a Table')),
            alertBox,
            h('div', { class: 'book-layout' },
                h('section', { class: 'cust-card' },
                    h('h2', { style: 'margin:0 0 14px;font-size:20px;' }, 'Reservation Details'),
                    h('div', { class: 'cust-field' }, h('label', { for: 'bk-date' }, 'Dining Date *'), dateIn),
                    h('div', { class: 'cust-field' },
                        h('div', { id: 'bk-slot-lbl', style: 'font-size:14px;font-weight:600;margin-bottom:4px;' }, 'Arrival Time Slot (10:00 – 21:30, ≥ 1 hour ahead) *'),
                        slotsBox),
                    h('div', { class: 'cust-field' },
                        h('label', { for: 'bk-guests' }, 'Number of Guests (1–12) *'),
                        guestsPills, guestsIn),
                    h('div', { class: 'cust-field' }, h('label', { for: 'bk-notes' }, 'Special Notes (optional)'), notesIn)),
                summaryBox)
        );
    }

    window.CustomerViews = window.CustomerViews || {};
    window.CustomerViews.renderBook = renderBook;
})(window);
