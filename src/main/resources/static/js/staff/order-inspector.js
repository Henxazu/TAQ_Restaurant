/**
 * [M3] Staff POS right inspector for OCCUPIED / PAYMENT_REQUESTED tables (<200 lines).
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, badge = UI.badge, money = UI.money, toast = UI.toast;

    function openAddDishesModal(order, onAdded) {
        var qtyMap = {}, allDishes = [];
        var listBox = h('div', { class: 'stock-list' }, UI.skeleton(4, 'line'));
        var searchInput = h('input', {
            type: 'search', class: 'staff-input',
            'aria-label': 'Search available dishes to add',
            placeholder: 'Search dish name...'
        });
        var submitBtn = h('button', { type: 'button', class: 'btn btn-primary', disabled: true }, 'Add Selected Dishes');

        function selectedLines() {
            return Object.keys(qtyMap).filter(function (id) { return qtyMap[id] > 0; }).map(function (id) {
                return { menuItemId: Number(id), quantity: qtyMap[id] };
            });
        }

        function redrawList() {
            var q = searchInput.value.trim().toLowerCase();
            var filtered = allDishes.filter(function (d) { return d.isAvailable && (!q || d.name.toLowerCase().indexOf(q) !== -1); });
            submitBtn.disabled = selectedLines().length === 0;
            if (!filtered.length) {
                listBox.replaceChildren(h('p', { class: 'text-secondary' }, 'No available dishes match your search.'));
                return;
            }
            listBox.replaceChildren.apply(listBox, filtered.map(function (d) {
                var qty = qtyMap[d.id] || 0;
                return h('div', { class: 'stock-row tabular-nums' },
                    h('div', {},
                        h('strong', {}, d.name),
                        h('div', { class: 'item-row-sub' }, d.categoryName + ' • ' + money(d.price))),
                    h('div', { class: 'item-row-actions' },
                        h('button', {
                            type: 'button', class: 'btn btn-ghost btn-sm', disabled: qty === 0,
                            'aria-label': 'Decrease ' + d.name,
                            onclick: function () { qtyMap[d.id] = Math.max(0, qty - 1); redrawList(); }
                        }, '−'),
                        h('span', { class: 'qty-count' }, String(qty)),
                        h('button', {
                            type: 'button', class: 'btn btn-outline btn-sm', disabled: qty >= 20,
                            'aria-label': 'Increase ' + d.name,
                            onclick: function () { qtyMap[d.id] = Math.min(20, qty + 1); redrawList(); }
                        }, '+'))
                );
            }));
        }

        searchInput.addEventListener('input', redrawList);
        var dlg = UI.openDialog({
            title: 'Add Dishes to Table ' + (order.tableCode || ''),
            content: h('div', {}, searchInput, listBox),
            actions: [
                h('button', { type: 'button', class: 'btn btn-ghost', onclick: function () { dlg.close(); } }, 'Cancel'),
                submitBtn
            ]
        });

        submitBtn.addEventListener('click', function () {
            var items = selectedLines();
            if (!items.length) { return; }
            submitBtn.disabled = true; submitBtn.textContent = 'Adding...';
            api('POST', '/staff/orders/' + order.orderId + '/items', { items: items })
                .then(function () { toast('Added dishes to Table ' + (order.tableCode || '') + '.'); dlg.close(); onAdded(); })
                .catch(function (err) { submitBtn.disabled = false; submitBtn.textContent = 'Add Selected Dishes'; toast(err.message, 'error'); });
        });

        api('GET', '/menu?availableOnly=true')
            .then(function (dishes) { allDishes = dishes || []; redrawList(); })
            .catch(function (err) { listBox.replaceChildren(UI.errorState(err.message)); });
    }

    function changeStatus(itemId, nextStatus, btn, onDone) {
        btn.disabled = true;
        api('PATCH', '/staff/order-items/' + itemId + '/status', { status: nextStatus })
            .then(function () { toast('Item updated to ' + nextStatus + '.'); onDone(); })
            .catch(function (err) { btn.disabled = false; toast(err.message, 'error'); });
    }

    function renderItemRow(item, orderLocked, onRefresh) {
        var controls = badge(item.status);
        if (!orderLocked && item.status === 'PENDING') {
            controls = h('div', { class: 'item-row-actions' },
                h('button', {
                    type: 'button', class: 'btn btn-primary btn-sm',
                    onclick: function (e) { changeStatus(item.id, 'COOKING', e.currentTarget, onRefresh); }
                }, '🔥 Start Cooking'),
                h('button', {
                    type: 'button', class: 'btn btn-danger btn-sm', 'aria-label': 'Cancel ' + item.name,
                    onclick: function (e) { changeStatus(item.id, 'CANCELLED', e.currentTarget, onRefresh); }
                }, '✕ Cancel'));
        } else if (!orderLocked && item.status === 'COOKING') {
            controls = h('div', { class: 'item-row-actions' },
                h('button', {
                    type: 'button', class: 'btn btn-success btn-sm',
                    onclick: function (e) { changeStatus(item.id, 'SERVED', e.currentTarget, onRefresh); }
                }, '✓ Mark Served'));
        }
        return h('div', { class: 'item-row tabular-nums ' + item.status },
            h('div', {},
                h('strong', {}, item.quantity + '× ' + item.name),
                h('div', { class: 'item-row-sub' }, money(item.unitPrice) + ' each • ' + money(item.lineTotal))),
            controls);
    }

    function renderGroup(title, list, locked, onRefresh) {
        return list.length > 0 && h('div', { class: 'insp-section' },
            h('h3', {}, title + ' (' + list.length + ')'),
            h('div', { class: 'item-group' }, list.map(function (i) { return renderItemRow(i, locked, onRefresh); })));
    }

    function renderOrderInspector(container, table, order, callbacks) {
        if (!order) {
            container.replaceChildren(
                h('div', { class: 'insp-header' }, h('h2', {}, 'Table ' + table.tableCode), badge(table.status)),
                h('p', { class: 'text-secondary' }, 'No open bill is linked to this table yet.'));
            return;
        }
        var items = order.items || [];
        var pending = items.filter(function (i) { return i.status === 'PENDING'; });
        var cooking = items.filter(function (i) { return i.status === 'COOKING'; });
        var served = items.filter(function (i) { return i.status === 'SERVED'; });
        var cancelled = items.filter(function (i) { return i.status === 'CANCELLED'; });
        var canCheckout = served.length > 0 && pending.length === 0 && cooking.length === 0;

        container.replaceChildren(
            h('div', { class: 'insp-header tabular-nums' },
                h('div', {},
                    h('h2', {}, 'Table ' + (order.tableCode || table.tableCode) + ' • Bill #' + order.orderId),
                    h('span', { class: 'insp-sub' }, (order.customerName || 'Seated Guest') + ' • Seated ' + (order.elapsedMinutes || 0) + ' min')),
                h('div', { class: 'item-row-actions' },
                    badge(order.status),
                    h('button', {
                        type: 'button', class: 'btn btn-outline btn-sm', disabled: order.status !== 'ACTIVE',
                        onclick: function () { openAddDishesModal(order, callbacks.refresh); }
                    }, '+ Add Dishes'))),
            !items.length && h('p', { class: 'text-secondary' }, 'No dishes ordered yet. Use "+ Add Dishes" to take an order.'),
            renderGroup('Pending Kitchen', pending, false, callbacks.refresh),
            renderGroup('Cooking Now', cooking, false, callbacks.refresh),
            renderGroup('Served', served, true, callbacks.refresh),
            cancelled.length > 0 && h('details', { class: 'insp-section' },
                h('summary', { class: 'insp-summary-toggle' }, 'Cancelled items (' + cancelled.length + ')'),
                h('div', { class: 'item-group item-group-spaced' },
                    cancelled.map(function (i) { return renderItemRow(i, true, callbacks.refresh); }))),
            h('div', { class: 'insp-total-bar tabular-nums' },
                h('div', {},
                    h('div', { class: 'item-row-sub' }, 'Current Total'),
                    h('span', { class: 'insp-total-amount' }, money(order.totalAmount))),
                h('button', {
                    type: 'button', class: 'btn btn-primary', disabled: !canCheckout,
                    title: canCheckout ? 'Open counter checkout' : 'Serve or cancel all preparing dishes before checkout',
                    onclick: function () { window.StaffViews.openCheckoutModal(order, callbacks.onCheckedOut); }
                }, '💳 Cashier Checkout'))
        );
    }

    window.StaffViews = window.StaffViews || {};
    window.StaffViews.renderOrderInspector = renderOrderInspector;
})(window);
