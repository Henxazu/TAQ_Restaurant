/**
 * [M2] Customer Screen C3: Active Dine-in Order Tracking & Bill Request Modals (Task 18, <170 lines).
 * Polls GET /api/v1/customer/orders/active every 10s, pausing redraw while any <dialog> is open.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, badge = UI.badge, money = UI.money, when = UI.when, toast = UI.toast;

    function handleRequestBillClick(order, onRequested) {
        var items = order.items || [];
        var preparing = items.filter(function (i) { return i.status === 'PENDING' || i.status === 'COOKING'; });
        var served = items.filter(function (i) { return i.status === 'SERVED'; });

        if (preparing.length > 0) {
            var dlg = UI.openDialog({
                title: 'Dishes Still Being Prepared',
                content: h('div', {},
                    h('p', {}, 'You still have ' + preparing.length + ' dish(es) being prepared. Please ask Staff to cancel pending items or wait until all dishes are served before requesting the bill.'),
                    h('ul', { style: 'padding-left:20px;margin:12px 0;' }, preparing.map(function (i) {
                        return h('li', { style: 'margin-bottom:6px;' }, i.quantity + '× ' + i.name + ' — ', badge(i.status));
                    }))),
                actions: [
                    h('button', { type: 'button', class: 'btn btn-primary', onclick: function () { dlg.close(); } }, 'Understood')
                ]
            });
            return;
        }

        if (served.length === 0) {
            var emptyDlg = UI.openDialog({
                title: 'No Served Dishes Yet',
                content: h('p', {}, 'No dishes have been served to your table yet. Please order or wait for dishes to be served first.'),
                actions: [
                    h('button', { type: 'button', class: 'btn btn-primary', onclick: function () { emptyDlg.close(); } }, 'OK')
                ]
            });
            return;
        }

        UI.confirmDialog({
            title: 'Request Bill for Table ' + order.tableCode + '?',
            message: 'Total payable: ' + money(order.totalAmount) + ' (' + served.length + ' served dishes). Further add-on ordering will lock while Staff prepares your invoice.',
            confirmLabel: '💸 Confirm Bill Request',
            onConfirm: function () {
                api('POST', '/customer/orders/active/request-bill')
                    .then(function () {
                        toast('Bill requested! Please proceed to the counter or wait for Staff.');
                        onRequested();
                    })
                    .catch(function (err) { toast(err.message, 'error'); });
            }
        });
    }

    function renderOrder(container, ctx) {
        var contentBox = h('div', {}, UI.skeleton(4, 'line'));
        container.replaceChildren(
            h('div', { class: 'cust-page-head' }, h('h1', { tabindex: '-1' }, 'My Active Table Order')),
            contentBox
        );

        function draw(order) {
            if (UI.hasOpenDialog()) { return; }
            ctx.activeOrder = order || null;
            if (ctx.syncChrome) { ctx.syncChrome(); }

            if (!order) {
                contentBox.replaceChildren(UI.emptyState(
                    'You have no active table order right now',
                    'Your live table bill appears here once Staff checks in your confirmed reservation at the restaurant.',
                    h('div', { style: 'display:inline-flex;gap:8px;flex-wrap:wrap;justify-content:center;' },
                        h('a', { class: 'btn btn-primary', href: '#bookings' }, 'View My Bookings'),
                        h('a', { class: 'btn btn-outline', href: '#menu' }, 'Browse Menu'))
                ));
                return;
            }

            var items = order.items || [];
            var pendingCount = items.filter(function (i) { return i.status === 'PENDING'; }).length;
            var cookingCount = items.filter(function (i) { return i.status === 'COOKING'; }).length;
            var servedCount = items.filter(function (i) { return i.status === 'SERVED'; }).length;
            var billReq = order.status === 'PAYMENT_REQUESTED';

            contentBox.replaceChildren(
                billReq
                    ? h('div', { class: 'dining-banner bill-req tabular-nums', style: 'border-radius:var(--radius-lg);margin-bottom:16px;' },
                        '🟣 Bill requested for Table ' + order.tableCode + ' (#' + order.orderId + ') — Staff is preparing your invoice for counter settlement.')
                    : null,
                h('section', { class: 'order-banner tabular-nums', 'aria-label': 'Table session summary' },
                    h('div', {},
                        h('strong', { style: 'font-size:18px;' }, 'Table ' + (order.tableCode || '—') + ' • Order #ORD-' + order.orderId),
                        h('div', { class: 'text-secondary', style: 'font-size:13px;' },
                            'Opened: ' + when(order.createdAt) + ' • Auto-updates every 10s')),
                    h('div', { style: 'display:flex;align-items:center;gap:8px;' },
                        badge(order.status),
                        h('button', {
                            type: 'button', class: 'btn btn-ghost btn-sm',
                            onclick: function () { if (ctx.poller) { ctx.poller.refreshNow(); } }
                        }, '↻ Refresh'))),
                h('section', { class: 'progress-steps tabular-nums', 'aria-label': 'Preparation progress' },
                    h('div', { class: 'progress-step' + (pendingCount > 0 ? ' active' : '') }, '1. Waiting Kitchen (' + pendingCount + ')'),
                    h('div', { class: 'progress-step' + (cookingCount > 0 ? ' active' : '') }, '2. Cooking (' + cookingCount + ')'),
                    h('div', { class: 'progress-step' + (servedCount > 0 && pendingCount === 0 && cookingCount === 0 ? ' active' : '') }, '3. Served (' + servedCount + ')')),
                h('div', { class: 'cust-card cust-table-wrap tabular-nums' },
                    !items.length
                        ? h('p', { class: 'text-secondary' }, 'No dishes on this table yet. Tap "+ Order More Dishes" to add items.')
                        : h('table', { class: 'cust-table' },
                            h('thead', {}, h('tr', {},
                                h('th', {}, 'Dish'), h('th', {}, 'Qty'), h('th', {}, 'Amount'), h('th', {}, 'Status'), h('th', {}, ''))),
                            h('tbody', {}, items.map(function (it) {
                                var canc = it.status === 'CANCELLED';
                                return h('tr', { style: canc ? 'text-decoration:line-through;opacity:0.65;' : '' },
                                    h('td', {}, h('strong', {}, it.name)),
                                    h('td', {}, String(it.quantity)),
                                    h('td', {}, canc ? '0đ' : money(it.lineTotal)),
                                    h('td', {}, badge(it.status)),
                                    h('td', {}, it.status === 'PENDING' && order.status === 'ACTIVE' && h('button', {
                                        type: 'button', class: 'btn btn-outline btn-sm',
                                        onclick: function () {
                                            UI.confirmDialog({
                                                title: 'Cancel "' + it.name + '"?',
                                                message: 'Remove this pending dish from your table bill?',
                                                confirmLabel: 'Cancel Dish', danger: true,
                                                onConfirm: function () {
                                                    api('PATCH', '/customer/orders/active/items/' + it.id + '/cancel')
                                                        .then(function (updated) { toast('Dish cancelled.'); draw(updated); })
                                                        .catch(function (err) { toast(err.message, 'error'); });
                                                }
                                            });
                                        }
                                    }, '✕ Cancel')));
                            }))),
                    h('div', { style: 'display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:12px;padding-top:16px;' },
                        h('div', {},
                            h('span', { class: 'text-secondary' }, 'Current Table Total: '),
                            h('strong', { style: 'font-size:22px;color:var(--color-primary-default);' }, money(order.totalAmount))),
                        h('div', { style: 'display:flex;flex-wrap:wrap;gap:8px;' },
                            h('button', {
                                type: 'button', class: 'btn btn-outline',
                                disabled: order.status !== 'ACTIVE',
                                onclick: function () { window.location.hash = 'menu'; }
                            }, '+ Order More Dishes'),
                            h('button', {
                                type: 'button', class: 'btn btn-primary',
                                disabled: order.status !== 'ACTIVE',
                                onclick: function () {
                                    handleRequestBillClick(order, function () { if (ctx.poller) { ctx.poller.refreshNow(); } });
                                }
                            }, '💸 Request Bill'))))
            );
        }

        ctx.poller = window.CustomerOrderPoll.create({
            onData: draw,
            onError: function (err) { contentBox.replaceChildren(UI.errorState(err.message, function () { ctx.poller.refreshNow(); })); }
        });
        ctx.poller.start();
    }

    window.CustomerViews = window.CustomerViews || {};
    window.CustomerViews.renderOrder = renderOrder;
})(window);
