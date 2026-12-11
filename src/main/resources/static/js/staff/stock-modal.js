/**
 * [M1/M3] Staff POS Quick Out-of-Stock Toggle Modal (Task 9).
 * Calls PATCH /api/v1/staff/menu/{id}/stock via accessible role="switch" controls.
 */
(function (window) {
    'use strict';

    var h = window.UI.h;
    var api = window.UI.api;
    var money = window.UI.money;
    var toast = window.UI.toast;
    var openDialog = window.UI.openDialog;

    function openQuickStockModal() {
        var dishes = [];
        var listBox = h('div', { class: 'stock-list' }, window.UI.skeleton(5, 'line'));
        var searchInput = h('input', {
            type: 'search',
            'aria-label': 'Filter menu items by name',
            placeholder: 'Filter dishes by name or category...',
            style: 'width:100%;min-height:44px;padding:8px 12px;border:1px solid var(--color-border-default);border-radius:var(--radius-md);'
        });

        function renderRows() {
            var q = searchInput.value.trim().toLowerCase();
            var filtered = dishes.filter(function (d) {
                return !q || d.name.toLowerCase().indexOf(q) !== -1 || (d.categoryName || '').toLowerCase().indexOf(q) !== -1;
            });
            if (!filtered.length) {
                listBox.replaceChildren(h('p', { class: 'text-secondary' }, 'No dishes match your filter.'));
                return;
            }
            listBox.replaceChildren.apply(listBox, filtered.map(function (dish) {
                var available = Boolean(dish.isAvailable);
                var toggleBtn = h('button', {
                    type: 'button',
                    class: 'ui-switch',
                    role: 'switch',
                    'aria-checked': available,
                    'aria-label': 'Toggle availability for ' + dish.name,
                    onclick: function () {
                        toggleBtn.disabled = true;
                        api('PATCH', '/staff/menu/' + dish.id + '/stock?isAvailable=' + (!available))
                            .then(function (updated) {
                                dish.isAvailable = updated.isAvailable;
                                toast(dish.name + (dish.isAvailable ? ' marked Available.' : ' marked Out of Stock.'),
                                      dish.isAvailable ? 'success' : 'warning');
                                renderRows();
                            })
                            .catch(function (err) {
                                toggleBtn.disabled = false;
                                toast(err.message, 'error');
                            });
                    }
                });
                return h('div', { class: 'stock-row tabular-nums' },
                    h('div', {},
                        h('strong', {}, dish.name),
                        h('div', { class: 'text-secondary' },
                            (dish.categoryName || '') + ' • ' + money(dish.price) + ' • '
                            + (available ? 'In Stock' : 'Out of Stock'))),
                    toggleBtn
                );
            }));
        }

        searchInput.addEventListener('input', renderRows);

        var dlg = openDialog({
            title: '⚡ Quick Dish Availability Toggle',
            content: h('div', {}, searchInput, listBox),
            actions: [
                h('button', { type: 'button', class: 'btn btn-primary', onclick: function () { dlg.close(); } }, 'Done')
            ]
        });

        api('GET', '/menu')
            .then(function (data) { dishes = data || []; renderRows(); })
            .catch(function (err) { listBox.replaceChildren(window.UI.errorState(err.message)); });
    }

    window.StaffViews = window.StaffViews || {};
    window.StaffViews.openQuickStockModal = openQuickStockModal;
})(window);
