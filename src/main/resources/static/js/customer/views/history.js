/**
 * [M1/M2] Customer Order History, Bookings List & Printable Digital Receipt (Task 16, <175 lines).
 * Routes: #history, #bookings, #receipt/{id}.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, badge = UI.badge, money = UI.money, when = UI.when, toast = UI.toast;

    function tabHeader(activeKey, title) {
        return h('div', { class: 'cust-page-head' },
            h('h1', { tabindex: '-1' }, title),
            h('div', { class: 'pill-strip', role: 'group', 'aria-label': 'History sections' },
                h('a', { class: 'ui-pill', href: '#history', 'aria-pressed': activeKey === 'history', style: 'text-decoration:none;' }, '🧾 Dining Orders'),
                h('a', { class: 'ui-pill', href: '#bookings', 'aria-pressed': activeKey === 'bookings', style: 'text-decoration:none;' }, '📅 Table Bookings')));
    }

    function renderHistory(container) {
        var body = h('div', {}, UI.skeleton(4, 'line'));
        container.replaceChildren(tabHeader('history', 'Order & Receipt History'), body);

        api('GET', '/auth/history/orders')
            .then(function (orders) {
                if (!orders || !orders.length) {
                    body.replaceChildren(UI.emptyState(
                        'No past orders yet',
                        'Once you dine in or pre-order dishes with a table reservation, your bills and receipts appear here.',
                        h('a', { class: 'btn btn-primary', href: '#menu' }, 'Browse Menu')
                    ));
                    return;
                }
                body.replaceChildren(h('div', { class: 'cust-card cust-table-wrap tabular-nums' },
                    h('table', { class: 'cust-table' },
                        h('thead', {}, h('tr', {},
                            h('th', {}, 'Order'), h('th', {}, 'Date'), h('th', {}, 'Table'),
                            h('th', {}, 'Status'), h('th', {}, 'Total'), h('th', {}, ''))),
                        h('tbody', {}, orders.map(function (o) {
                            return h('tr', {},
                                h('td', {}, h('strong', {}, '#ORD-' + o.orderId)),
                                h('td', {}, when(o.paidAt || o.createdAt)),
                                h('td', {}, o.tableCode || '—'),
                                h('td', {}, badge(o.status)),
                                h('td', {}, h('strong', {}, money(o.totalAmount))),
                                h('td', {}, h('a', { class: 'btn btn-outline btn-sm', href: '#receipt/' + o.orderId }, 'View Receipt')));
                        })))));
            })
            .catch(function (err) { body.replaceChildren(UI.errorState(err.message, function () { renderHistory(container); })); });
    }

    function renderBookings(container) {
        var body = h('div', {}, UI.skeleton(4, 'line'));
        container.replaceChildren(tabHeader('bookings', 'My Table Bookings'), body);

        function load() {
            api('GET', '/customer/reservations')
                .then(function (list) {
                    if (!list || !list.length) {
                        body.replaceChildren(UI.emptyState(
                            'No table reservations yet',
                            'Book a table in advance and optionally pre-order dishes so everything is ready on arrival.',
                            h('a', { class: 'btn btn-primary', href: '#book' }, 'Book a Table')
                        ));
                        return;
                    }
                    body.replaceChildren(h('div', { class: 'cust-card cust-table-wrap tabular-nums' },
                        h('table', { class: 'cust-table' },
                            h('thead', {}, h('tr', {},
                                h('th', {}, 'Booking'), h('th', {}, 'Arrival Time'), h('th', {}, 'Guests'),
                                h('th', {}, 'Table'), h('th', {}, 'Status'), h('th', {}, 'Notes / Reason'), h('th', {}, ''))),
                            h('tbody', {}, list.map(function (r) {
                                return h('tr', {},
                                    h('td', {}, h('strong', {}, '#RES-' + r.id)),
                                    h('td', {}, when(r.reservationDateTime)),
                                    h('td', {}, r.guestCount + ' guests'),
                                    h('td', {}, r.tableCode || 'Pending'),
                                    h('td', {}, badge(r.status)),
                                    h('td', { class: 'text-secondary' }, r.rejectReason || r.specialNotes || '—'),
                                    h('td', {}, r.status === 'RES_PENDING' && h('button', {
                                        type: 'button', class: 'btn btn-outline btn-sm',
                                        onclick: function () {
                                            UI.confirmDialog({
                                                title: 'Cancel Booking #RES-' + r.id + '?',
                                                message: 'Your pending table reservation and any linked pre-order will be cancelled.',
                                                confirmLabel: 'Cancel Booking', danger: true,
                                                onConfirm: function () {
                                                    api('PATCH', '/customer/reservations/' + r.id + '/cancel')
                                                        .then(function () { toast('Reservation cancelled.', 'warning'); load(); })
                                                        .catch(function (err) { toast(err.message, 'error'); });
                                                }
                                            });
                                        }
                                    }, 'Cancel')));
                            })))));
                })
                .catch(function (err) { body.replaceChildren(UI.errorState(err.message, load)); });
        }
        load();
    }

    function renderReceipt(container, ctx, orderId) {
        var body = h('div', {}, UI.skeleton(4, 'line'));
        container.replaceChildren(
            h('div', { class: 'cust-page-head no-print' },
                h('h1', { tabindex: '-1' }, 'Digital Receipt'),
                h('div', { style: 'display:flex;gap:8px;' },
                    h('a', { class: 'btn btn-ghost btn-sm', href: '#history' }, '← Back to History'),
                    h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function () { window.print(); } }, '🖨 Print Receipt'))),
            body
        );

        if (!orderId || !/^\d+$/.test(orderId)) {
            body.replaceChildren(UI.emptyState('Receipt not found', 'The requested receipt ID is invalid.', h('a', { class: 'btn btn-outline', href: '#history' }, 'Back to Order History')));
            return;
        }

        api('GET', '/customer/orders/' + orderId + '/invoice')
            .then(function (inv) {
                body.replaceChildren(h('article', { class: 'cust-card tabular-nums', style: 'max-width:540px;margin:0 auto;' },
                    h('div', { style: 'display:flex;justify-content:space-between;align-items:flex-start;gap:12px;border-bottom:1px solid var(--color-border-default);padding-bottom:12px;margin-bottom:12px;' },
                        h('div', {},
                            h('h2', { style: 'margin:0 0 4px;' }, 'TAQ Restaurant Receipt'),
                            h('div', { class: 'text-secondary', style: 'font-size:13px;' }, inv.invoiceNumber)),
                        badge(inv.status)),
                    h('div', { style: 'display:grid;grid-template-columns:1fr 1fr;gap:8px;font-size:14px;margin-bottom:16px;' },
                        h('div', {}, h('span', { class: 'text-secondary' }, 'Guest: '), h('strong', {}, inv.customerName || 'Guest')),
                        h('div', {}, h('span', { class: 'text-secondary' }, 'Table: '), h('strong', {}, inv.tableCode || '—')),
                        h('div', {}, h('span', { class: 'text-secondary' }, 'Issued: '), when(inv.issuedAt)),
                        h('div', {}, h('span', { class: 'text-secondary' }, 'Payment: '), (inv.paymentMethod || 'Unpaid').replace(/_/g, ' '))),
                    h('table', { class: 'cust-table' },
                        h('thead', {}, h('tr', {}, h('th', {}, 'Dish'), h('th', {}, 'Qty'), h('th', {}, 'Unit'), h('th', {}, 'Total'))),
                        h('tbody', {}, (inv.items || []).map(function (it) {
                            var canc = it.status === 'CANCELLED';
                            return h('tr', { style: canc ? 'text-decoration:line-through;opacity:0.65;' : '' },
                                h('td', {}, it.name + (canc ? ' (Cancelled)' : '')),
                                h('td', {}, String(it.quantity)),
                                h('td', {}, money(it.unitPrice)),
                                h('td', {}, canc ? '0đ' : money(it.lineTotal)));
                        }))),
                    h('div', { style: 'display:flex;justify-content:space-between;align-items:center;padding-top:14px;font-size:18px;' },
                        h('strong', {}, 'Grand Total (' + inv.itemCount + ' items)'),
                        h('strong', { style: 'color:var(--color-primary-default);font-size:22px;' }, money(inv.grandTotal)))
                ));
            })
            .catch(function (err) {
                body.replaceChildren(UI.emptyState('Receipt not found', err.message, h('a', { class: 'btn btn-outline', href: '#history' }, 'Back to Order History')));
            });
    }

    window.CustomerViews = window.CustomerViews || {};
    window.CustomerViews.renderHistory = renderHistory;
    window.CustomerViews.renderBookings = renderBookings;
    window.CustomerViews.renderReceipt = renderReceipt;
})(window);
