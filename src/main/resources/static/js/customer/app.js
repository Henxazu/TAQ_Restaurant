/**
 * [M1/M2] Customer Portal router shell, shared cart state & top/bottom navigation (Task 15, <165 lines).
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, money = UI.money, toast = UI.toast;
    var topbarEl = document.getElementById('cust-topbar');
    var bannerEl = document.getElementById('cust-dining-banner');
    var mainEl = document.getElementById('app');
    var bottomEl = document.getElementById('cust-bottombar');

    var ctx = {
        me: null,
        activeOrder: null,
        poller: null,
        cart: loadCart(),
        soldOutDishName: null
    };

    function loadCart() {
        try { return JSON.parse(sessionStorage.getItem('cart')) || {}; } catch (e) { return {}; }
    }
    function saveCart() {
        try { sessionStorage.setItem('cart', JSON.stringify(ctx.cart)); } catch (e) { /* in-memory fallback */ }
    }

    ctx.changeCart = function (dish, delta) {
        var line = ctx.cart[dish.id] || { id: dish.id, name: dish.name, price: Number(dish.price), quantity: 0 };
        line.quantity = Math.min(20, line.quantity + delta);
        if (line.quantity > 0) { ctx.cart[dish.id] = line; } else { delete ctx.cart[dish.id]; }
        ctx.soldOutDishName = null;
        saveCart();
        drawChrome();
    };
    ctx.cartItems = function () {
        return Object.keys(ctx.cart).map(function (id) { return { menuItemId: Number(id), quantity: ctx.cart[id].quantity }; });
    };
    ctx.cartCount = function () {
        return Object.keys(ctx.cart).reduce(function (s, id) { return s + ctx.cart[id].quantity; }, 0);
    };
    ctx.cartTotal = function () {
        return Object.keys(ctx.cart).reduce(function (s, id) { return s + ctx.cart[id].price * ctx.cart[id].quantity; }, 0);
    };
    ctx.emptyCart = function () { ctx.cart = {}; ctx.soldOutDishName = null; saveCart(); drawChrome(); };

    ctx.requireCustomer = function (pendingDish, returnHash) {
        if (ctx.me && ctx.me.role === 'ROLE_CUSTOMER') { return true; }
        try {
            if (pendingDish) {
                sessionStorage.setItem('taq_pending_add', JSON.stringify({
                    id: pendingDish.id, name: pendingDish.name, price: pendingDish.price
                }));
            }
            sessionStorage.setItem('taq_return_url', '/menu' + (returnHash || '#menu'));
        } catch (e) { /* ignore */ }
        window.location.assign('/');
        return false;
    };

    ctx.refreshActiveOrder = function () {
        if (!ctx.me) { ctx.activeOrder = null; drawChrome(); return Promise.resolve(null); }
        return api('GET', '/customer/orders/active')
            .then(function (ord) { ctx.activeOrder = ord || null; drawChrome(); return ctx.activeOrder; })
            .catch(function () { ctx.activeOrder = null; drawChrome(); return null; });
    };

    function currentRoute() {
        var raw = (window.location.hash || '#menu').slice(1);
        if (raw.indexOf('receipt/') === 0) { return { key: 'receipt', param: raw.slice(8) }; }
        return { key: raw || 'menu', param: null };
    }

    function drawChrome() {
        var cur = currentRoute().key;
        var navLinks = [
            ['menu', '🍲', 'Menu', false],
            ['book', '📅', 'Book', false],
            ['order', '🍽', 'My Table', true],
            ['history', '🧾', 'History', true],
            ['profile', '👤', 'Profile', true]
        ];
        var count = ctx.cartCount();
        var hasServed = ctx.activeOrder && (ctx.activeOrder.items || []).some(function (i) { return i.status === 'SERVED'; });

        topbarEl.replaceChildren(
            h('a', { class: 'cust-brand', href: '#menu' },
                'TAQ Restaurant',
                ctx.activeOrder && h('span', { class: 'ui-badge AVAILABLE tabular-nums' }, '🟢 Table ' + ctx.activeOrder.tableCode)),
            h('nav', { class: 'cust-nav cust-nav-links', 'aria-label': 'Customer navigation' },
                navLinks.filter(function (n) { return ctx.me || !n[3]; }).map(function (n) {
                    var active = cur === n[0] || (n[0] === 'history' && (cur === 'bookings' || cur === 'receipt'));
                    return h('a', { href: '#' + n[0], 'aria-current': active ? 'page' : null }, n[2]);
                })),
            h('div', { class: 'cust-nav tabular-nums' },
                count > 0 && h('a', { class: 'btn btn-outline btn-sm', href: '#book' }, '🛒 Cart (' + count + ' • ' + money(ctx.cartTotal()) + ')'),
                ctx.me
                    ? h('button', {
                        type: 'button', class: 'btn btn-ghost btn-sm',
                        onclick: function () { api('POST', '/auth/logout').then(function () { ctx.me = null; ctx.activeOrder = null; ctx.emptyCart(); window.location.hash = 'menu'; route(); }); }
                    }, 'Log out')
                    : h('a', { class: 'btn btn-primary btn-sm', href: '/' }, 'Sign In / Register'))
        );

        if (ctx.activeOrder && cur !== 'order') {
            var billReq = ctx.activeOrder.status === 'PAYMENT_REQUESTED';
            bannerEl.replaceChildren(h('div', { class: 'dining-banner' + (billReq ? ' bill-req' : '') },
                h('span', {}, billReq
                    ? '🟣 Bill requested for Table ' + ctx.activeOrder.tableCode + ' — staff is preparing your invoice.'
                    : '🟢 You are dining at Table ' + ctx.activeOrder.tableCode + ' • Any dishes you add will join your table bill.'),
                h('a', { class: 'btn btn-outline btn-sm', href: '#order' }, 'View My Table →')));
        } else {
            bannerEl.replaceChildren();
        }

        bottomEl.replaceChildren.apply(bottomEl, navLinks.map(function (n) {
            var active = cur === n[0] || (n[0] === 'history' && (cur === 'bookings' || cur === 'receipt'));
            return h('a', { class: 'bottom-tab', href: '#' + n[0], 'aria-current': active ? 'page' : null },
                h('span', { 'aria-hidden': 'true', style: 'font-size:17px;' }, n[1]),
                h('span', {}, n[2]),
                n[0] === 'order' && hasServed && h('span', { class: 'served-dot', title: 'Dishes served' }));
        }));
    }

    function route() {
        if (ctx.poller) { ctx.poller.stop(); ctx.poller = null; }
        var r = currentRoute();
        var views = window.CustomerViews;
        var map = {
            menu: ['Public Menu', false, function () { views.renderMenu(mainEl, ctx); }],
            book: ['Book a Table', true, function () { views.renderBook(mainEl, ctx); }],
            bookings: ['My Table Bookings', true, function () { views.renderBookings(mainEl, ctx); }],
            order: ['Active Table Order', true, function () { views.renderOrder(mainEl, ctx); }],
            history: ['Order & Booking History', true, function () { views.renderHistory(mainEl, ctx); }],
            receipt: ['Digital Receipt', true, function () { views.renderReceipt(mainEl, ctx, r.param); }],
            profile: ['My Profile', true, function () { views.renderProfile(mainEl, ctx); }]
        };
        var entry = map[r.key] || map.menu;
        if (entry[1] && !ctx.requireCustomer(null, '#' + (window.location.hash.slice(1) || 'menu'))) { return; }
        drawChrome();
        entry[2]();
        UI.focusPageHeading(entry[0]);
    }

    ctx.syncChrome = drawChrome;
    ctx.reroute = route;
    window.addEventListener('hashchange', route);

    api('GET', '/auth/me')
        .then(function (user) {
            if (user && user.role && user.role !== 'ROLE_CUSTOMER') {
                window.location.replace(user.redirectUrl || (user.role === 'ROLE_ADMIN' ? '/admin/dashboard' : '/staff/dashboard'));
                return;
            }
            ctx.me = user && user.role === 'ROLE_CUSTOMER' ? user : null;
            if (ctx.me) {
                try {
                    var pending = JSON.parse(sessionStorage.getItem('taq_pending_add'));
                    if (pending && pending.id) {
                        sessionStorage.removeItem('taq_pending_add');
                        ctx.changeCart(pending, 1);
                        toast('Added "' + pending.name + '" to your cart!');
                    }
                } catch (e) { /* ignore */ }
            }
            return ctx.refreshActiveOrder().then(route);
        })
        .catch(function () { ctx.me = null; route(); });
})(window);
