/* [M2] Customer pages. All text is inserted as text nodes, never as HTML. */
(function () {
    'use strict';

    var app = document.getElementById('app');
    var me = null;
    var poller = null;
    var cart = loadCart();

    // ------------------------------------------------------------ helpers

    function h(tag, attrs) {
        var el = document.createElement(tag);
        Object.keys(attrs || {}).forEach(function (key) {
            var value = attrs[key];
            if (value === null || value === undefined || value === false) { return; }
            if (key.indexOf('on') === 0) { el.addEventListener(key.slice(2), value); }
            else if (key === 'class') { el.className = value; }
            else if (key === 'value') { el.value = value; }
            else { el.setAttribute(key, value === true ? '' : value); }
        });
        Array.prototype.slice.call(arguments, 2).forEach(function add(child) {
            if (Array.isArray(child)) { child.forEach(add); }
            else if (child !== null && child !== undefined && child !== false) {
                el.appendChild(child.nodeType ? child : document.createTextNode(String(child)));
            }
        });
        // A select value only sticks once its options exist.
        if (tag === 'select' && attrs && attrs.value !== undefined) { el.value = attrs.value; }
        return el;
    }

    function show() {
        app.replaceChildren.apply(app, Array.prototype.slice.call(arguments).filter(Boolean));
    }

    function toast(message) {
        var box = document.getElementById('toast');
        box.textContent = message;
        box.style.display = 'block';
        clearTimeout(box.timer);
        box.timer = setTimeout(function () { box.style.display = 'none'; }, 4000);
    }

    function api(method, url, body) {
        return fetch('/api/v1' + url, {
            method: method,
            headers: body ? { 'Content-Type': 'application/json' } : {},
            body: body ? JSON.stringify(body) : undefined
        }).then(function (response) {
            return response.json().then(function (json) {
                if (!response.ok || !json.success) {
                    var details = json.data && !Array.isArray(json.data) ? Object.values(json.data).join('. ') : '';
                    throw new Error(details || json.message || 'Request failed');
                }
                return json.data;
            });
        });
    }

    function fail(error) { toast(error.message); }

    /** Calls the API, then runs next. */
    function act(method, url, body, next) {
        api(method, url, body).then(next || route).catch(fail);
    }

    function button(label, onclick, ghost, disabled) {
        return h('button', { type: 'button', class: ghost ? 'ghost' : '', onclick: onclick, disabled: disabled }, label);
    }

    function badge(status) { return h('span', { class: 'badge ' + status }, status.replace(/_/g, ' ')); }
    function money(value) { return Number(value || 0).toLocaleString('vi-VN') + 'đ'; }
    function when(value) { return value ? value.replace('T', ' ').slice(0, 16) : ''; }

    function table(headers, rows) {
        return h('div', { class: 'card scroll' }, h('table', {},
            h('tr', {}, headers.map(function (t) { return h('th', {}, t); })),
            rows.map(function (cells) {
                return h('tr', {}, cells.map(function (c) { return h('td', {}, c); }));
            })));
    }

    /** fields: [name, label, type, value, options] */
    function form(title, fields, submitLabel, onSubmit) {
        var inputs = {};
        var nodes = fields.map(function (f) {
            var input;
            if (f[2] === 'select') {
                input = h('select', { value: f[3] }, f[4].map(function (o) { return h('option', { value: o[0] }, o[1]); }));
            } else if (f[2] === 'textarea') {
                input = h('textarea', { value: f[3] || '' });
            } else {
                input = h('input', { type: f[2], value: f[3] === undefined || f[3] === null ? '' : f[3] });
            }
            inputs[f[0]] = input;
            return h('label', {}, f[1], input);
        });
        return h('form', {
            class: 'card', onsubmit: function (event) {
                event.preventDefault();
                var values = {};
                Object.keys(inputs).forEach(function (k) { values[k] = inputs[k].value; });
                onSubmit(values);
            }
        }, h('h2', {}, title), nodes, h('button', {}, submitLabel));
    }

    // ------------------------------------------------------------ cart

    function loadCart() {
        try { return JSON.parse(sessionStorage.getItem('cart')) || {}; } catch (e) { return {}; }
    }

    function saveCart() {
        try { sessionStorage.setItem('cart', JSON.stringify(cart)); } catch (e) { /* cart stays in memory */ }
    }

    function changeCart(dish, delta) {
        var line = cart[dish.id] || { name: dish.name, price: dish.price, quantity: 0 };
        line.quantity = Math.min(20, line.quantity + delta);
        if (line.quantity > 0) { cart[dish.id] = line; } else { delete cart[dish.id]; }
        saveCart();
    }

    function cartItems() {
        return Object.keys(cart).map(function (id) { return { menuItemId: Number(id), quantity: cart[id].quantity }; });
    }

    function cartCard(redraw, actions) {
        var total = 0;
        var lines = Object.keys(cart).map(function (id) {
            var line = cart[id];
            total += line.price * line.quantity;
            var dish = { id: id, name: line.name, price: line.price };
            return h('div', { class: 'row' }, h('span', {}, line.name + ' × ' + line.quantity),
                h('span', { class: 'actions' },
                    button('−', function () { changeCart(dish, -1); redraw(); }, true),
                    button('+', function () { changeCart(dish, 1); redraw(); }, true)));
        });
        return h('div', { class: 'card' }, h('h2', {}, 'Your cart'),
            lines.length ? lines : h('p', {}, 'The cart is empty.'),
            h('strong', {}, 'Total ' + money(total)), actions);
    }

    function emptyCart() { cart = {}; saveCart(); }

    // ------------------------------------------------------------ public

    function menuView() {
        var filter = { categoryId: '', keyword: '', availableOnly: false };
        var list = h('div', { class: 'grid' });
        var side = h('div', {});
        var customer = me && me.role === 'ROLE_CUSTOMER';
        var dining = null;

        function drawCart() {
            if (!customer) { return; }
            side.replaceChildren(cartCard(drawCart, h('div', { class: 'actions' },
                h('a', { href: '#book' }, 'Book with these dishes'),
                dining && button('Add to table ' + dining.tableCode, function () {
                    act('POST', '/customer/orders/active/items', { items: cartItems() }, function () {
                        emptyCart(); location.hash = 'order';
                    });
                }, false, !cartItems().length || dining.status !== 'ACTIVE'))));
        }

        function load() {
            var query = '?keyword=' + encodeURIComponent(filter.keyword) + '&availableOnly=' + filter.availableOnly
                + (filter.categoryId ? '&categoryId=' + filter.categoryId : '');
            api('GET', '/menu' + query).then(function (dishes) {
                list.replaceChildren.apply(list, dishes.length ? dishes.map(function (d) {
                    return h('div', { class: 'card' },
                        d.imageUrl && h('img', { src: d.imageUrl, alt: d.name }),
                        h('small', {}, d.categoryName), h('h3', {}, d.name), h('p', {}, d.description || ''),
                        h('div', { class: 'row' }, h('strong', {}, money(d.price)),
                            !d.isAvailable ? h('span', { class: 'badge CANCELLED' }, 'Out of stock')
                                : customer && button('+ Add', function () { changeCart(d, 1); drawCart(); })));
                }) : [h('p', {}, 'No dishes found matching your criteria.')]);
            }).catch(fail);
        }

        var category = h('select', { onchange: function (e) { filter.categoryId = e.target.value; load(); } },
            h('option', { value: '' }, 'All categories'));
        api('GET', '/menu/categories').then(function (cats) {
            cats.forEach(function (c) { category.appendChild(h('option', { value: c.id }, c.name)); });
        }).catch(fail);

        show(h('h1', {}, 'Menu'),
            h('div', { class: 'card grid' },
                h('input', { placeholder: 'Search dishes', oninput: function (e) { filter.keyword = e.target.value; load(); } }),
                category,
                h('label', {}, h('input', { type: 'checkbox', onchange: function (e) { filter.availableOnly = e.target.checked; load(); } }), ' In stock only')),
            side, list);
        load();
        drawCart();
        if (customer) {
            api('GET', '/customer/orders/active').then(function (o) { dining = o; drawCart(); }).catch(fail);
        }
    }

    function loginView() {
        show(form('Log in', [['email', 'Email or phone', 'text'], ['password', 'Password', 'password']], 'Log in',
            function (v) {
                api('POST', '/auth/login', v).then(function (user) {
                    if (user.role !== 'ROLE_CUSTOMER') {
                        window.location.assign(user.redirectUrl || (user.role === 'ROLE_ADMIN' ? '/admin/dashboard' : '/staff/dashboard'));
                        return;
                    }
                    me = user;
                    if (location.hash === '#menu') { route(); } else { location.hash = 'menu'; }
                }).catch(fail);
            }),
        form('Create an account', [['fullName', 'Full name', 'text'], ['email', 'Email', 'email'],
            ['phone', 'Phone (10 digits)', 'tel'], ['password', 'Password (letters and numbers)', 'password'],
            ['confirmPassword', 'Confirm password', 'password']], 'Register',
            function (v) {
                act('POST', '/auth/register', v, function () { toast('Account created. Please log in.'); });
            }));
    }

    // ------------------------------------------------------------ customer

    function bookView() {
        var side = h('div', {});
        (function drawCart() { side.replaceChildren(cartCard(drawCart, h('p', {}, 'Dishes here are pre-ordered with the booking.'))); })();
        show(form('Book a table', [['date', 'Date', 'date'], ['time', 'Time (10:00 to 21:30)', 'time'],
            ['guestCount', 'Guests (1 to 12)', 'number', 2], ['specialNotes', 'Special notes', 'textarea']], 'Send booking',
            function (v) {
                act('POST', '/customer/reservations', {
                    reservationDateTime: v.date && v.time ? v.date + 'T' + v.time + ':00' : null,
                    guestCount: Number(v.guestCount), specialNotes: v.specialNotes, items: cartItems()
                }, function () { emptyCart(); toast('Booking sent'); location.hash = 'bookings'; });
            }), side);
    }

    function bookingsView() {
        api('GET', '/customer/reservations').then(function (list) {
            show(h('h1', {}, 'My bookings'), table(['Time', 'Guests', 'Status', 'Table', 'Notes', ''], list.map(function (r) {
                return [when(r.reservationDateTime), r.guestCount, badge(r.status), r.tableCode || '-',
                    r.rejectReason || r.specialNotes || '',
                    r.status === 'RES_PENDING' && button('Cancel', function () {
                        act('PATCH', '/customer/reservations/' + r.id + '/cancel');
                    }, true)];
            })));
        }).catch(fail);
    }

    function orderView() {
        function draw(order) {
            if (!order) {
                show(h('h1', {}, 'My table'), h('p', {}, 'You have no active table order. It appears after staff check you in.'));
                return;
            }
            show(h('h1', {}, 'Table ' + order.tableCode), h('p', {}, badge(order.status), ' Updates every 10 seconds'),
                table(['Dish', 'Qty', 'Amount', 'Status', ''], order.items.map(function (i) {
                    return [i.name, i.quantity, money(i.lineTotal), badge(i.status),
                        i.status === 'PENDING' && order.status === 'ACTIVE' && button('Cancel', function () {
                            act('PATCH', '/customer/orders/active/items/' + i.id + '/cancel', null, poller.refreshNow);
                        }, true)];
                })),
                h('h2', {}, 'Total ' + money(order.totalAmount)),
                h('div', { class: 'actions' }, button('Refresh', poller.refreshNow, true),
                    button('Order more', function () { location.hash = 'menu'; }, true, order.status !== 'ACTIVE'),
                    button('Request bill', function () {
                        act('POST', '/customer/orders/active/request-bill', null, poller.refreshNow);
                    }, false, order.status !== 'ACTIVE')));
        }
        poller = window.CustomerOrderPoll.create({ onData: draw, onError: fail });
        poller.start();
    }

    // ------------------------------------------------------------ routing

    // hash: [label, view, needs login]
    var routes = {
        menu: ['Menu', menuView, false],
        book: ['Book a table', bookView, true],
        bookings: ['My bookings', bookingsView, true],
        order: ['My table', orderView, true]
    };

    function drawNav() {
        var current = location.hash.slice(1) || 'menu';
        var nav = document.getElementById('nav');
        nav.replaceChildren.apply(nav, Object.keys(routes).filter(function (k) { return me || !routes[k][2]; }).map(function (k) {
            return h('a', { href: '#' + k, class: k === current ? 'on' : '' }, routes[k][0]);
        }).concat(me ? button('Log out', function () {
            act('POST', '/auth/logout', null, function () { me = null; emptyCart(); location.hash = 'menu'; route(); });
        }, true) : h('a', { href: '#login' }, 'Log in')));
    }

    function route() {
        if (poller) { poller.stop(); poller = null; }
        var target = routes[location.hash.slice(1) || 'menu'];
        drawNav();
        show();
        if (!target || (target[2] && !me)) { loginView(); return; }
        target[1]();
    }

    window.addEventListener('hashchange', route);
    api('GET', '/auth/me')
        .then(function (user) {
            if (user && user.role && user.role !== 'ROLE_CUSTOMER') {
                window.location.replace(user.redirectUrl || (user.role === 'ROLE_ADMIN' ? '/admin/dashboard' : '/staff/dashboard'));
                return;
            }
            me = user && user.role === 'ROLE_CUSTOMER' ? user : null;
            route();
        })
        .catch(function () { me = null; route(); });
})();
