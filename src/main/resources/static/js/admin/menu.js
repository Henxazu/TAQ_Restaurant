/**
 * [M1] Admin Screen A2: Menu & Category Management (Task 12, <200 lines).
 * Category CRUD + active switch, dish drawer CRUD, 1-click stock switch, and soft delete.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, money = UI.money, toast = UI.toast;

    function field(id, label, el) {
        el.id = id;
        return h('div', { class: 'admin-field' }, h('label', { for: id }, label), el);
    }

    function openCategoriesModal(categories, onChanged) {
        var listBox = h('div', { class: 'stock-list' }), alertBox = h('div', {}), editingId = null;
        var nameIn = h('input', { type: 'text', class: 'admin-input', required: true, placeholder: 'e.g. Chef Specials' });
        var descIn = h('input', { type: 'text', class: 'admin-input', placeholder: 'Optional short description' });
        var saveBtn = h('button', { type: 'submit', class: 'btn btn-primary btn-sm' }, 'Add Category');
        var cancelBtn = h('button', {
            type: 'button', class: 'btn btn-ghost btn-sm', style: 'display:none;',
            onclick: function () { editingId = null; nameIn.value = ''; descIn.value = ''; saveBtn.textContent = 'Add Category'; cancelBtn.style.display = 'none'; }
        }, 'Cancel Edit');

        function drawRows(cats) {
            listBox.replaceChildren.apply(listBox, cats.map(function (c) {
                var active = Boolean(c.isActive);
                return h('div', { class: 'stock-row' },
                    h('div', {}, h('strong', {}, c.name + (active ? '' : ' (Hidden)')),
                        c.description && h('div', { class: 'text-secondary', style: 'font-size:12px;' }, c.description)),
                    h('div', { class: 'row-actions' },
                        h('button', {
                            type: 'button', class: 'ui-switch', role: 'switch', 'aria-checked': active,
                            'aria-label': 'Toggle active status for category ' + c.name,
                            onclick: function (e) {
                                e.currentTarget.disabled = true;
                                api('PATCH', '/admin/menu/categories/' + c.id + '/active?isActive=' + (!active))
                                    .then(function () { toast('Category updated.'); refreshCats(); onChanged(); })
                                    .catch(function (err) { e.currentTarget.disabled = false; toast(err.message, 'error'); });
                            }
                        }),
                        h('button', {
                            type: 'button', class: 'btn btn-ghost btn-sm',
                            onclick: function () {
                                editingId = c.id; nameIn.value = c.name; descIn.value = c.description || '';
                                saveBtn.textContent = 'Save Category'; cancelBtn.style.display = 'inline-flex'; nameIn.focus();
                            }
                        }, 'Edit')));
            }));
        }

        function refreshCats() { api('GET', '/admin/menu/categories').then(drawRows).catch(function (err) { toast(err.message, 'error'); }); }
        drawRows(categories);

        var formEl = h('form', {
            onsubmit: function (e) {
                e.preventDefault(); alertBox.replaceChildren(); saveBtn.disabled = true;
                api(editingId ? 'PUT' : 'POST', editingId ? '/admin/menu/categories/' + editingId : '/admin/menu/categories',
                    { name: nameIn.value.trim(), description: descIn.value.trim() })
                    .then(function () {
                        toast(editingId ? 'Category updated.' : 'Category created.');
                        editingId = null; nameIn.value = ''; descIn.value = '';
                        saveBtn.textContent = 'Add Category'; cancelBtn.style.display = 'none';
                        refreshCats(); onChanged();
                    })
                    .catch(function (err) { alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, err.message)); })
                    .then(function () { saveBtn.disabled = false; });
            }
        }, alertBox, field('cat-name', 'Category Name', nameIn), field('cat-desc', 'Description', descIn), h('div', { class: 'row-actions' }, saveBtn, cancelBtn));

        var dlg = UI.openDialog({
            title: 'Manage Menu Categories',
            content: h('div', {}, formEl, h('hr', { style: 'border:0;border-top:1px solid var(--color-border-default);margin:16px 0;' }), listBox),
            actions: [h('button', { type: 'button', class: 'btn btn-primary', onclick: function () { dlg.close(); } }, 'Done')]
        });
    }

    function openDishDrawer(dish, categories, onSaved) {
        if (!categories.length) { toast('Please create a menu category first.', 'warning'); return; }
        var alertBox = h('div', {});
        var nameIn = h('input', { type: 'text', class: 'admin-input', required: true, value: dish ? dish.name : '' });
        var catSel = h('select', { class: 'admin-select', value: dish ? dish.categoryId : categories[0].id },
            categories.map(function (c) { return h('option', { value: c.id }, c.name + (c.isActive ? '' : ' (Hidden)')); }));
        var priceIn = h('input', { type: 'number', class: 'admin-input', min: '1', step: 'any', required: true, value: dish ? dish.price : '' });
        var imgIn = h('input', { type: 'text', class: 'admin-input', placeholder: '/images/dishes/bo-bit-tet.svg', value: dish && dish.imageUrl ? dish.imageUrl : '' });
        var descIn = h('textarea', { class: 'admin-textarea', rows: '3', value: dish && dish.description ? dish.description : '' });
        var availIn = h('input', { type: 'checkbox', checked: dish ? Boolean(dish.isAvailable) : true });
        var saveBtn = h('button', { type: 'button', class: 'btn btn-primary' }, dish ? 'Save Changes' : 'Create Dish');

        var dlg = UI.openDialog({
            title: dish ? 'Edit Dish — ' + dish.name : 'Add New Dish', drawer: true,
            content: h('div', {}, alertBox, field('dish-name', 'Dish Name *', nameIn), field('dish-cat', 'Category *', catSel),
                field('dish-price', 'Unit Price (VND, > 0) *', priceIn), field('dish-img', 'Image URL', imgIn),
                field('dish-desc', 'Short Description', descIn),
                h('label', { style: 'display:flex;align-items:center;gap:8px;font-weight:600;cursor:pointer;' }, availIn, 'Available for ordering now')),
            actions: [h('button', { type: 'button', class: 'btn btn-ghost', onclick: function () { dlg.close(); } }, 'Cancel'), saveBtn]
        });

        saveBtn.addEventListener('click', function () {
            alertBox.replaceChildren();
            var priceNum = Number(priceIn.value);
            if (!nameIn.value.trim() || !(priceNum > 0)) {
                alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, 'Dish name is required and price must be greater than 0.'));
                return;
            }
            saveBtn.disabled = true;
            api(dish ? 'PUT' : 'POST', dish ? '/admin/menu/items/' + dish.id : '/admin/menu/items', {
                categoryId: Number(catSel.value), name: nameIn.value.trim(), price: priceNum,
                imageUrl: imgIn.value.trim(), description: descIn.value.trim(), isAvailable: availIn.checked
            }).then(function () { toast(dish ? 'Dish updated.' : 'Dish created.'); dlg.close(); onSaved(); })
              .catch(function (err) { saveBtn.disabled = false; alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, err.message)); });
        });
    }

    function renderMenu(container) {
        var filter = { categoryId: '', keyword: '' }, categories = [];
        var pillsBox = h('div', { class: 'admin-toolbar-group', role: 'group', 'aria-label': 'Filter by category' });
        var searchIn = h('input', { type: 'search', class: 'admin-input', 'aria-label': 'Search dishes', placeholder: 'Search dish name...' });
        var tableArea = h('div', {}, UI.skeleton(5, 'line'));

        function drawPills() {
            var all = [{ id: '', name: 'All Categories', isActive: true }].concat(categories);
            pillsBox.replaceChildren.apply(pillsBox, all.map(function (c) {
                return h('button', {
                    type: 'button', class: 'ui-pill', 'aria-pressed': String(filter.categoryId) === String(c.id),
                    onclick: function () { filter.categoryId = c.id; drawPills(); loadItems(); }
                }, c.name + (c.isActive === false ? ' (Hidden)' : ''));
            }));
        }

        function loadItems() {
            var q = '?keyword=' + encodeURIComponent(filter.keyword) + (filter.categoryId ? '&categoryId=' + filter.categoryId : '');
            api('GET', '/admin/menu/items' + q).then(function (items) {
                if (!items.length) {
                    tableArea.replaceChildren(UI.emptyState('No dishes match your filter', 'Clear filters or add a new dish.', 'Reset Filters',
                        function () { filter.categoryId = ''; filter.keyword = ''; searchIn.value = ''; drawPills(); loadItems(); }));
                    return;
                }
                tableArea.replaceChildren(h('div', { class: 'admin-table-wrap' },
                    h('table', { class: 'admin-table tabular-nums' },
                        h('thead', {}, h('tr', {}, h('th', {}, 'Photo'), h('th', {}, 'Dish'), h('th', {}, 'Category'), h('th', {}, 'Price'), h('th', {}, 'In Stock'), h('th', {}, 'Actions'))),
                        h('tbody', {}, items.map(function (d) {
                            var avail = Boolean(d.isAvailable);
                            return h('tr', {},
                                h('td', {}, d.imageUrl ? h('img', { class: 'dish-thumb', src: d.imageUrl, alt: d.name }) : h('div', { class: 'dish-thumb' })),
                                h('td', {}, h('strong', {}, d.name), d.description && h('div', { class: 'text-secondary hide-tablet', style: 'font-size:12px;' }, d.description)),
                                h('td', {}, d.categoryName || '—'),
                                h('td', {}, h('strong', {}, money(d.price))),
                                h('td', {}, h('button', {
                                    type: 'button', class: 'ui-switch', role: 'switch', 'aria-checked': avail, 'aria-label': 'Toggle ' + d.name + ' availability',
                                    onclick: function (e) {
                                        e.currentTarget.disabled = true;
                                        api('PATCH', '/staff/menu/' + d.id + '/stock?isAvailable=' + (!avail))
                                            .then(function (u) { toast(u.name + (u.isAvailable ? ' marked Available.' : ' marked Out of Stock.'), u.isAvailable ? 'success' : 'warning'); loadItems(); })
                                            .catch(function (err) { e.currentTarget.disabled = false; toast(err.message, 'error'); });
                                    }
                                })),
                                h('td', {}, h('div', { class: 'row-actions' },
                                    h('button', { type: 'button', class: 'btn btn-ghost btn-sm', onclick: function () { openDishDrawer(d, categories, loadItems); } }, 'Edit'),
                                    h('button', {
                                        type: 'button', class: 'btn btn-outline btn-sm',
                                        onclick: function () {
                                            UI.confirmDialog({
                                                title: 'Remove "' + d.name + '" from Menu?',
                                                message: 'Performs a soft delete so historical invoices remain intact.',
                                                confirmLabel: 'Remove Dish', danger: true,
                                                onConfirm: function () {
                                                    api('DELETE', '/admin/menu/items/' + d.id).then(function () { toast('Dish removed from catalog.'); loadItems(); })
                                                        .catch(function (err) { toast(err.message, 'error'); });
                                                }
                                            });
                                        }
                                    }, 'Delete'))));
                        })))));
            }).catch(function (err) { tableArea.replaceChildren(UI.errorState(err.message, loadItems)); });
        }

        function reloadAll() {
            api('GET', '/admin/menu/categories').then(function (cats) { categories = cats || []; drawPills(); loadItems(); })
                .catch(function (err) { tableArea.replaceChildren(UI.errorState(err.message, reloadAll)); });
        }

        searchIn.addEventListener('input', function () { filter.keyword = searchIn.value; loadItems(); });
        container.replaceChildren(
            h('div', { class: 'admin-header' }, h('h1', { tabindex: '-1' }, 'Menu & Category Management'),
                h('div', { class: 'row-actions' },
                    h('button', { type: 'button', class: 'btn btn-outline btn-sm', onclick: function () { openCategoriesModal(categories, reloadAll); } }, '+ Manage Categories'),
                    h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function () { openDishDrawer(null, categories, loadItems); } }, '+ Add New Dish'))),
            h('div', { class: 'admin-toolbar' }, pillsBox, searchIn), tableArea);
        reloadAll();
    }

    window.AdminViews = window.AdminViews || {};
    window.AdminViews.renderMenu = renderMenu;
})(window);
