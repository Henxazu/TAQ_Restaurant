/**
 * [M1/M3] Admin Back-Office Portal shell & hash router (Task 11, <120 lines).
 * Routes: #reports, #menu, #tables, #staff. Restricted strictly to ROLE_ADMIN.
 */
(function () {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api;
    var sidebarEl = document.getElementById('admin-sidebar');
    var mainEl = document.getElementById('admin-main');

    var NAV_ITEMS = [
        { key: 'reports', icon: '📊', label: 'Revenue Reports', title: 'Revenue & Performance Analytics', render: function () { window.AdminViews.renderReports(mainEl); } },
        { key: 'menu', icon: '🍲', label: 'Menu Catalog', title: 'Menu & Category Management', render: function () { window.AdminViews.renderMenu(mainEl); } },
        { key: 'tables', icon: '🪑', label: 'Dining Tables', title: 'Dining Table Layout', render: function () { window.AdminViews.renderTables(mainEl); } },
        { key: 'staff', icon: '👥', label: 'Staff Accounts', title: 'Staff Workforce Governance', render: function () { window.AdminViews.renderStaff(mainEl); } }
    ];

    function currentKey() {
        var raw = (window.location.hash || '#reports').slice(1);
        for (var i = 0; i < NAV_ITEMS.length; i++) {
            if (NAV_ITEMS[i].key === raw) { return raw; }
        }
        return 'reports';
    }

    function renderSidebar(activeKey) {
        sidebarEl.replaceChildren(
            h('div', {},
                h('a', { class: 'admin-brand', href: '#reports', title: 'TAQ Restaurant Admin' },
                    'TAQ ', h('span', { class: 'admin-brand-text' }, 'Admin')),
                h('nav', { class: 'admin-nav', 'aria-label': 'Admin modules' }, NAV_ITEMS.map(function (item) {
                    var active = item.key === activeKey;
                    return h('a', {
                        class: 'admin-nav-link',
                        href: '#' + item.key,
                        title: item.label,
                        'aria-current': active ? 'page' : null
                    },
                        h('span', { class: 'admin-nav-icon', 'aria-hidden': 'true' }, item.icon),
                        h('span', { class: 'admin-nav-label' }, item.label));
                }))),
            h('div', { class: 'admin-side-footer' },
                h('a', { class: 'admin-nav-link', href: '/staff/dashboard', title: 'Open Staff POS' },
                    h('span', { class: 'admin-nav-icon', 'aria-hidden': 'true' }, '🖥'),
                    h('span', { class: 'admin-nav-label' }, 'Staff POS')),
                h('button', {
                    type: 'button', class: 'btn btn-ghost btn-sm', title: 'Log out',
                    onclick: function () { api('POST', '/auth/logout').then(function () { window.location.assign('/'); }); }
                }, h('span', { 'aria-hidden': 'true' }, '⎋'), h('span', { class: 'admin-nav-label' }, 'Log out')))
        );
    }

    function route() {
        var key = currentKey();
        renderSidebar(key);
        var target = NAV_ITEMS.filter(function (n) { return n.key === key; })[0] || NAV_ITEMS[0];
        target.render();
        UI.focusPageHeading(target.title);
    }

    mainEl.replaceChildren(UI.skeleton(4));

    api('GET', '/auth/me')
        .then(function (user) {
            if (!user || user.role !== 'ROLE_ADMIN') {
                window.location.replace('/');
                return;
            }
            window.addEventListener('hashchange', route);
            route();
        })
        .catch(function () { window.location.replace('/'); });
})();
