/**
 * [M1/M2] Customer Screen C1: Public Menu, Category Pills, Inline Stepper & Sticky Cart (Task 17, <190 lines).
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, money = UI.money, toast = UI.toast;

    function renderMenu(container, ctx) {
        var filter = { categoryId: '', keyword: '', availableOnly: false };
        var categories = [], dishes = [];
        var pillsBox = h('div', { class: 'pill-strip', role: 'group', 'aria-label': 'Dish categories' });
        var gridArea = h('div', {}, UI.skeleton(6));
        var sideCartArea = h('aside', { class: 'cart-sidebar', 'aria-label': 'Pre-order and table cart' });
        var mobileCartArea = h('div', {});

        var searchIn = h('input', {
            type: 'search', class: 'menu-search', 'aria-label': 'Search dishes by name',
            placeholder: 'Search dish name or flavor...'
        });
        var availCheck = h('input', { type: 'checkbox' });

        function handleAdd(dish, delta) {
            if (!ctx.requireCustomer(dish, '#menu')) { return; }
            ctx.changeCart(dish, delta);
            drawGrid();
            drawCarts();
        }

        function submitAddToActiveTable(btn) {
            if (!ctx.cartCount()) { return; }
            btn.disabled = true;
            api('POST', '/customer/orders/active/items', { items: ctx.cartItems() })
                .then(function () {
                    ctx.emptyCart();
                    toast('Dishes sent to Table ' + ctx.activeOrder.tableCode + '!');
                    window.location.hash = 'order';
                })
                .catch(function (err) {
                    btn.disabled = false;
                    toast(err.message, 'error');
                });
        }

        function drawPills() {
            var all = [{ id: '', name: 'All Dishes' }].concat(categories);
            pillsBox.replaceChildren.apply(pillsBox, all.map(function (c) {
                return h('button', {
                    type: 'button', class: 'ui-pill',
                    'aria-pressed': String(filter.categoryId) === String(c.id),
                    onclick: function () { filter.categoryId = c.id; drawPills(); loadDishes(); }
                }, c.name);
            }));
        }

        function drawGrid() {
            if (!dishes.length) {
                gridArea.replaceChildren(UI.emptyState(
                    'No dishes found matching your criteria',
                    'Try another category or clear your search filter.',
                    'Reset Filters',
                    function () {
                        filter.categoryId = ''; filter.keyword = ''; filter.availableOnly = false;
                        searchIn.value = ''; availCheck.checked = false;
                        drawPills(); loadDishes();
                    }
                ));
                return;
            }
            gridArea.replaceChildren(h('div', { class: 'dish-grid' }, dishes.map(function (d) {
                var inCart = ctx.cart[d.id];
                var qty = inCart ? inCart.quantity : 0;
                var actionEl;
                if (!d.isAvailable) {
                    actionEl = h('button', { type: 'button', class: 'btn btn-ghost btn-sm', disabled: true }, 'Out of Stock');
                } else if (qty > 0 && ctx.me) {
                    actionEl = h('div', { class: 'stepper tabular-nums' },
                        h('button', {
                            type: 'button', class: 'stepper-btn', 'aria-label': 'Decrease ' + d.name,
                            onclick: function () { handleAdd(d, -1); }
                        }, '−'),
                        h('span', { class: 'stepper-qty' }, String(qty)),
                        h('button', {
                            type: 'button', class: 'stepper-btn', 'aria-label': 'Increase ' + d.name,
                            onclick: function () { handleAdd(d, 1); }
                        }, '+'));
                } else {
                    actionEl = h('button', {
                        type: 'button', class: 'btn btn-primary btn-sm',
                        onclick: function () { handleAdd(d, 1); }
                    }, '+ Add');
                }

                return h('article', { class: 'dish-card tabular-nums' },
                    h('div', { class: 'dish-media' },
                        d.imageUrl && h('img', { src: d.imageUrl, alt: d.name, loading: 'lazy' }),
                        !d.isAvailable && h('div', { class: 'dish-soldout-overlay' }, 'OUT OF STOCK')),
                    h('div', { class: 'dish-body' },
                        h('span', { class: 'dish-cat' }, d.categoryName || 'Menu'),
                        h('h2', { class: 'dish-title' }, d.name),
                        d.description && h('p', { class: 'dish-desc' }, d.description),
                        h('div', { class: 'dish-footer' },
                            h('span', { class: 'dish-price' }, money(d.price)),
                            actionEl)));
            })));
        }

        function drawCarts() {
            var ids = Object.keys(ctx.cart);
            var count = ctx.cartCount();
            var total = ctx.cartTotal();
            var diningActive = ctx.activeOrder && ctx.activeOrder.status === 'ACTIVE';

            var ctaNode = diningActive
                ? h('div', { style: 'display:flex;flex-direction:column;gap:8px;margin-top:12px;' },
                    h('button', {
                        type: 'button', class: 'btn btn-primary', disabled: count === 0,
                        onclick: function (e) { submitAddToActiveTable(e.currentTarget); }
                    }, '+ Add to Table ' + ctx.activeOrder.tableCode),
                    h('a', { class: 'btn btn-ghost btn-sm', href: '#book' }, 'Or Pre-order for New Booking'))
                : h('div', { style: 'margin-top:12px;' },
                    h('button', {
                        type: 'button', class: 'btn btn-primary', style: 'width:100%;',
                        onclick: function () {
                            if (ctx.requireCustomer(null, '#book')) { window.location.hash = 'book'; }
                        }
                    }, count > 0 ? 'Continue to Book Table →' : 'Book a Table →'));

            sideCartArea.replaceChildren(h('div', { class: 'cust-card tabular-nums' },
                h('h2', { style: 'margin:0 0 12px;font-size:20px;' }, diningActive ? 'Add to Table ' + ctx.activeOrder.tableCode : 'Pre-Order Cart'),
                ids.length
                    ? h('div', {}, ids.map(function (id) {
                        var line = ctx.cart[id];
                        return h('div', { class: 'cart-line' },
                            h('div', {}, h('strong', {}, line.name), h('div', { class: 'text-secondary', style: 'font-size:12px;' }, money(line.price) + ' × ' + line.quantity)),
                            h('div', { class: 'stepper' },
                                h('button', { type: 'button', class: 'stepper-btn', 'aria-label': 'Decrease ' + line.name, onclick: function () { handleAdd(line, -1); } }, '−'),
                                h('span', { class: 'stepper-qty' }, String(line.quantity)),
                                h('button', { type: 'button', class: 'stepper-btn', 'aria-label': 'Increase ' + line.name, onclick: function () { handleAdd(line, 1); } }, '+')));
                    }))
                    : h('p', { class: 'text-secondary' }, 'Your cart is empty. Select dishes from the menu or book a table directly.'),
                h('div', { style: 'display:flex;justify-content:space-between;padding-top:12px;font-size:16px;' },
                    h('span', {}, 'Estimated Total'), h('strong', {}, money(total))),
                ctaNode
            ));

            if (count > 0) {
                mobileCartArea.replaceChildren(h('div', { class: 'mobile-sticky-cart tabular-nums no-print' },
                    h('span', { style: 'font-weight:600;font-size:14px;' }, '🛒 ' + count + ' dish' + (count > 1 ? 'es' : '') + ' • ' + money(total)),
                    diningActive
                        ? h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function (e) { submitAddToActiveTable(e.currentTarget); } }, 'Send to ' + ctx.activeOrder.tableCode)
                        : h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function () { if (ctx.requireCustomer(null, '#book')) { window.location.hash = 'book'; } } }, 'Book Table →')));
            } else {
                mobileCartArea.replaceChildren();
            }
        }

        function loadDishes() {
            gridArea.replaceChildren(UI.skeleton(6));
            var q = '?keyword=' + encodeURIComponent(filter.keyword) + '&availableOnly=' + filter.availableOnly
                + (filter.categoryId ? '&categoryId=' + filter.categoryId : '');
            api('GET', '/menu' + q)
                .then(function (list) { dishes = list || []; drawGrid(); })
                .catch(function (err) { gridArea.replaceChildren(UI.errorState(err.message, loadDishes)); });
        }

        searchIn.addEventListener('input', function () { filter.keyword = searchIn.value; loadDishes(); });
        availCheck.addEventListener('change', function () { filter.availableOnly = availCheck.checked; loadDishes(); });

        container.replaceChildren(
            h('div', { class: 'cust-page-head' }, h('h1', { tabindex: '-1' }, 'Our Dining Menu')),
            h('section', { class: 'menu-filter-bar', 'aria-label': 'Menu search and filters' },
                h('div', { class: 'menu-filter-top' },
                    searchIn,
                    h('label', { style: 'display:inline-flex;align-items:center;gap:8px;font-weight:600;font-size:14px;cursor:pointer;' },
                        availCheck, 'In stock only')),
                pillsBox),
            h('div', { class: 'menu-layout' }, gridArea, sideCartArea),
            mobileCartArea
        );

        api('GET', '/menu/categories').then(function (cats) { categories = cats || []; drawPills(); }).catch(function () {});
        loadDishes();
        drawCarts();
    }

    window.CustomerViews = window.CustomerViews || {};
    window.CustomerViews.renderMenu = renderMenu;
})(window);
