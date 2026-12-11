/**
 * [M3] Printable 80mm Thermal Receipt View (/staff/invoice?orderId=) — Task 10.
 */
(function () {
    'use strict';

    var h = window.UI.h;
    var api = window.UI.api;
    var money = window.UI.money;
    var when = window.UI.when;
    var badge = window.UI.badge;
    var main = document.getElementById('invoice-main');

    function renderNotFound(msg) {
        main.replaceChildren(
            window.UI.emptyState(
                'Invoice not available',
                msg || 'Select a table order from the Staff POS Floor Plan to view or print its receipt.',
                h('a', { class: 'btn btn-primary', href: '/staff/dashboard' }, '← Back to Floor Plan')
            )
        );
    }

    function renderReceipt(inv, autoPrint) {
        var lines = inv.items || [];
        main.replaceChildren(
            h('div', { class: 'insp-actions no-print', style: 'justify-content:space-between;margin-bottom:16px;' },
                h('a', { class: 'btn btn-ghost btn-sm', href: '/staff/dashboard' }, '← Back to Floor Plan'),
                h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function () { window.print(); } },
                    '🖨 Print Receipt')),
            h('article', { class: 'receipt-paper tabular-nums', 'aria-label': 'Receipt ' + inv.invoiceNumber },
                h('h1', { tabindex: '-1' }, 'TAQ RESTAURANT'),
                h('p', { class: 'receipt-sub' }, 'Warm & Modern Dining • Official Receipt'),
                h('div', { style: 'margin-bottom:10px;' },
                    h('div', {}, h('strong', {}, 'Invoice: '), inv.invoiceNumber),
                    h('div', {}, h('strong', {}, 'Table: '), inv.tableCode || '—'),
                    h('div', {}, h('strong', {}, 'Guest: '), inv.customerName || 'Walk-in Guest'),
                    h('div', {}, h('strong', {}, 'Issued: '), when(inv.issuedAt)),
                    inv.paidAt && h('div', {}, h('strong', {}, 'Paid At: '), when(inv.paidAt)),
                    h('div', {}, h('strong', {}, 'Method: '), (inv.paymentMethod || 'UNPAID').replace(/_/g, ' ')),
                    h('div', { style: 'margin-top:6px;' }, badge(inv.status))),
                h('table', { class: 'receipt-table' },
                    h('thead', {}, h('tr', {},
                        h('th', {}, 'Item'),
                        h('th', { class: 'num' }, 'Qty'),
                        h('th', { class: 'num' }, 'Total'))),
                    h('tbody', {}, lines.map(function (it) {
                        var cancelled = it.status === 'CANCELLED';
                        return h('tr', { class: cancelled ? 'receipt-cancelled' : '' },
                            h('td', {}, it.name + (cancelled ? ' (Cancelled)' : '')),
                            h('td', { class: 'num' }, String(it.quantity)),
                            h('td', { class: 'num' }, cancelled ? '0đ' : money(it.lineTotal)));
                    }))),
                h('div', { style: 'display:flex;justify-content:space-between;font-size:15px;margin-top:10px;' },
                    h('strong', {}, 'GRAND TOTAL (' + inv.itemCount + ' items)'),
                    h('strong', {}, money(inv.grandTotal))),
                h('p', { class: 'receipt-sub', style: 'margin-top:16px;' },
                    'Thank you for dining with TAQ Restaurant!'))
        );

        window.UI.focusPageHeading('Invoice ' + inv.invoiceNumber);
        if (autoPrint) {
            window.setTimeout(function () { window.print(); }, 300);
        }
    }

    var params = new URLSearchParams(window.location.search);
    var orderId = params.get('orderId');
    var autoPrint = params.get('autoprint') === '1';

    main.replaceChildren(window.UI.skeleton(3, 'line'));

    api('GET', '/auth/me')
        .then(function (user) {
            if (!user || (user.role !== 'ROLE_STAFF' && user.role !== 'ROLE_ADMIN')) {
                window.location.replace('/');
                return;
            }
            if (!orderId || !/^\d+$/.test(orderId)) {
                renderNotFound('Missing or invalid orderId query parameter.');
                return;
            }
            return api('GET', '/staff/orders/' + orderId + '/invoice').then(function (inv) {
                renderReceipt(inv, autoPrint);
            });
        })
        .catch(function (err) {
            if (err && (err.status === 401 || err.status === 403)) {
                window.location.replace('/');
                return;
            }
            renderNotFound(err ? err.message : 'Unable to load invoice.');
        });
})();
