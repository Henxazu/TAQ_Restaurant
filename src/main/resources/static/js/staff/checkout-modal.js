/**
 * [M3] Staff POS Counter Checkout <dialog> Modal (Task 10 - US-STAFF-03).
 * Settles payment atomically (CASH or BANK_TRANSFER) and opens printable 80mm invoice.
 */
(function (window) {
    'use strict';

    var h = window.UI.h;
    var api = window.UI.api;
    var money = window.UI.money;
    var toast = window.UI.toast;
    var openDialog = window.UI.openDialog;

    function openCheckoutModal(order, onCheckedOut) {
        var method = 'CASH';
        var servedItems = (order.items || []).filter(function (i) { return i.status === 'SERVED'; });
        var qrContainer = h('div', {});
        var methodCardsBox = h('div', { class: 'pay-methods', role: 'radiogroup', 'aria-label': 'Payment method' });

        function renderMethods() {
            var options = [
                ['CASH', '💵 Cash at Counter'],
                ['BANK_TRANSFER', '🏦 Bank Transfer (QR)']
            ];
            methodCardsBox.replaceChildren.apply(methodCardsBox, options.map(function (opt) {
                var active = method === opt[0];
                return h('label', { class: 'pay-card' + (active ? ' active' : '') },
                    h('input', {
                        type: 'radio', name: 'checkout-method', value: opt[0], checked: active,
                        onchange: function () { method = opt[0]; renderMethods(); }
                    }),
                    h('span', {}, opt[1]));
            }));
            qrContainer.replaceChildren(method === 'BANK_TRANSFER'
                ? h('div', { class: 'qr-box' },
                    h('img', {
                        src: '/images/qr-transfer.svg', alt: 'TAQ Restaurant bank transfer QR code',
                        width: '180', height: '180'
                    }),
                    h('div', { class: 'qr-caption' },
                        'Scan static QR • Ref: BILL-' + order.orderId + ' (' + money(order.totalAmount) + ')'))
                : null);
        }

        renderMethods();

        var confirmBtn = h('button', { type: 'button', class: 'btn btn-success' },
            '✓ Confirm Payment & Release Table');

        var dlg = openDialog({
            title: 'Counter Checkout — Table ' + (order.tableCode || '') + ' (#' + order.orderId + ')',
            content: h('div', { class: 'tabular-nums' },
                h('div', { class: 'staff-table-wrap' },
                    h('table', { class: 'staff-table' },
                        h('thead', {}, h('tr', {},
                            h('th', {}, 'Served Dish'),
                            h('th', { class: 'num' }, 'Qty'),
                            h('th', { class: 'num' }, 'Unit'),
                            h('th', { class: 'num' }, 'Amount'))),
                        h('tbody', {}, servedItems.map(function (it) {
                            return h('tr', {},
                                h('td', {}, h('strong', {}, it.name)),
                                h('td', { class: 'num' }, String(it.quantity)),
                                h('td', { class: 'num' }, money(it.unitPrice)),
                                h('td', { class: 'num' }, money(it.lineTotal)));
                        })))),
                h('div', { class: 'insp-total-bar' },
                    h('strong', {}, 'Grand Total (' + servedItems.length + ' served lines)'),
                    h('span', { class: 'insp-total-amount' }, money(order.totalAmount))),
                methodCardsBox,
                qrContainer),
            actions: [
                h('button', { type: 'button', class: 'btn btn-ghost', onclick: function () { dlg.close(); } }, 'Cancel'),
                confirmBtn
            ]
        });

        confirmBtn.addEventListener('click', function () {
            confirmBtn.disabled = true;
            confirmBtn.textContent = 'Processing payment...';
            api('POST', '/staff/orders/' + order.orderId + '/checkout', { paymentMethod: method })
                .then(function (invoice) {
                    toast('Payment confirmed! Table ' + (order.tableCode || '') + ' is now Available.');
                    dlg.close();
                    if (onCheckedOut) { onCheckedOut(invoice); }
                    window.location.assign('/staff/invoice?orderId=' + invoice.orderId + '&autoprint=1');
                })
                .catch(function (err) {
                    confirmBtn.disabled = false;
                    confirmBtn.textContent = '✓ Confirm Payment & Release Table';
                    toast(err.message, 'error');
                });
        });
    }

    window.StaffViews = window.StaffViews || {};
    window.StaffViews.openCheckoutModal = openCheckoutModal;
})(window);
