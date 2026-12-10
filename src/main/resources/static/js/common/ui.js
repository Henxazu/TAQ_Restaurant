/**
 * Shared accessible UI kit for TAQ_Restaurant portals (<200 lines).
 * Security rule: server strings are inserted exclusively as DOM text nodes.
 */
(function (window) {
    'use strict';

    var openDialogs = 0;
    var STATUS_META = {
        AVAILABLE: ['●', 'Available'], RESERVED: ['◷', 'Reserved'], OCCUPIED: ['●', 'Occupied'],
        PAYMENT_REQUESTED: ['🔔', 'Bill Requested'], MAINTENANCE: ['⚙', 'Maintenance'],
        RES_PENDING: ['◷', 'Pending Approval'], RES_CONFIRMED: ['✓', 'Confirmed'],
        RES_CHECKED_IN: ['●', 'Checked In'], RES_REJECTED: ['✕', 'Rejected'],
        RES_CANCELLED: ['✕', 'Cancelled'], RES_NO_SHOW: ['✕', 'No-Show'],
        COMPLETED: ['✓', 'Completed'], ACTIVE: ['●', 'Active'], PAID: ['✓', 'Paid'],
        CANCELLED: ['✕', 'Cancelled'], PENDING: ['◷', 'Pending'], COOKING: ['🔥', 'Cooking'],
        SERVED: ['✓', 'Served'], LOCKED: ['🔒', 'Locked']
    };

    function h(tag, attrs) {
        var el = document.createElement(tag);
        var props = attrs || {};
        Object.keys(props).forEach(function (key) {
            var val = props[key];
            if (val === null || val === undefined) { return; }
            if (key.indexOf('aria-') === 0) {
                el.setAttribute(key, String(val));
                return;
            }
            if (val === false) { return; }
            if (key.indexOf('on') === 0 && typeof val === 'function') {
                el.addEventListener(key.slice(2).toLowerCase(), val);
            } else if (key === 'class') {
                el.className = val;
            } else if (key === 'value' && tag !== 'select') {
                el.value = val;
            } else if (key === 'checked' || key === 'disabled' || key === 'readOnly' || key === 'required') {
                el[key] = Boolean(val);
            } else {
                el.setAttribute(key, val === true ? '' : String(val));
            }
        });
        Array.prototype.slice.call(arguments, 2).forEach(function append(child) {
            if (Array.isArray(child)) { child.forEach(append); }
            else if (child !== null && child !== undefined && child !== false) {
                el.appendChild(child.nodeType ? child : document.createTextNode(String(child)));
            }
        });
        if (tag === 'select' && props.value !== undefined && props.value !== null) {
            el.value = String(props.value);
        }
        return el;
    }

    function api(method, path, body) {
        return fetch('/api/v1' + path, {
            method: method,
            credentials: 'same-origin',
            headers: body ? { 'Content-Type': 'application/json', 'Accept': 'application/json' }
                          : { 'Accept': 'application/json' },
            body: body ? JSON.stringify(body) : undefined
        }).then(function (res) {
            return res.text().then(function (raw) {
                var json = null;
                try { json = raw ? JSON.parse(raw) : null; } catch (e) { json = null; }
                if (!res.ok || !json || json.success === false) {
                    var details = json && json.data && typeof json.data === 'object' && !Array.isArray(json.data)
                        ? Object.values(json.data).join(' ') : '';
                    var err = new Error(details || (json && json.message) || ('Request failed (' + res.status + ')'));
                    err.status = res.status;
                    err.fields = (json && json.data && typeof json.data === 'object') ? json.data : null;
                    throw err;
                }
                return json.data;
            });
        });
    }

    function money(value) { return Number(value || 0).toLocaleString('vi-VN') + 'đ'; }
    function when(iso) { return iso ? String(iso).replace('T', ' ').slice(0, 16) : '—'; }

    function badge(status) {
        var code = String(status || '');
        var meta = STATUS_META[code] || ['•', code.replace(/_/g, ' ')];
        return h('span', { class: 'ui-badge ' + code },
            h('span', { 'aria-hidden': 'true' }, meta[0]), h('span', {}, meta[1]));
    }

    function toast(message, variant) {
        var kind = variant || 'success';
        var stack = document.getElementById('ui-toast-stack');
        if (!stack) {
            stack = h('div', { id: 'ui-toast-stack', class: 'ui-toast-stack' });
            document.body.appendChild(stack);
        }
        var item = h('div', { class: 'ui-toast ' + kind, role: kind === 'error' ? 'alert' : 'status' },
            h('span', {}, message),
            h('button', { type: 'button', class: 'ui-toast-close', 'aria-label': 'Dismiss notification',
                onclick: function () { item.remove(); } }, '✕'));
        stack.appendChild(item);
        window.setTimeout(function () { if (item.parentNode) { item.remove(); } }, 4000);
    }

    function skeleton(count, kind) {
        var items = [];
        for (var i = 0; i < (count || 4); i++) {
            items.push(h('div', { class: 'ui-skeleton' + (kind === 'line' ? ' line' : '') }));
        }
        return h('div', { class: kind === 'line' ? '' : 'ui-skeleton-grid',
            role: 'status', 'aria-busy': 'true', 'aria-label': 'Loading content' }, items);
    }

    function emptyState(title, message, cta, onCta) {
        var actionNode = cta && cta.nodeType ? cta
            : (cta && onCta ? h('button', { type: 'button', class: 'btn btn-outline', onclick: onCta }, cta) : null);
        return h('div', { class: 'ui-empty', role: 'status' }, h('h3', {}, title),
            message && h('p', {}, message), actionNode);
    }

    function errorState(message, onRetry) {
        return h('div', { class: 'ui-error', role: 'alert' }, h('h3', {}, 'Unable to load data'),
            h('p', {}, message || 'Please check your connection and try again.'),
            onRetry && h('button', { type: 'button', class: 'btn btn-primary', onclick: onRetry }, 'Retry'));
    }

    function openDialog(opts) {
        var opener = document.activeElement;
        var titleId = 'dlg-title-' + Date.now();
        var closeBtn = h('button', { type: 'button', class: 'btn btn-ghost btn-sm', 'aria-label': 'Close dialog' }, '✕');
        var dlg = h('dialog', { class: 'ui-dialog' + (opts.drawer ? ' drawer' : ''), 'aria-labelledby': titleId },
            h('div', { class: 'ui-dialog-header' }, h('h2', { id: titleId }, opts.title || ''), closeBtn),
            h('div', { class: 'ui-dialog-body' }, opts.content),
            opts.actions && h('div', { class: 'ui-dialog-footer' }, opts.actions));
        function close() { if (dlg.open) { dlg.close(); } }
        closeBtn.addEventListener('click', close);
        dlg.addEventListener('click', function (e) { if (e.target === dlg) { close(); } });
        dlg.addEventListener('close', function () {
            openDialogs = Math.max(0, openDialogs - 1);
            dlg.remove();
            if (opts.onClose) { opts.onClose(); }
            if (opener && typeof opener.focus === 'function') { opener.focus(); }
        });
        document.body.appendChild(dlg);
        openDialogs++;
        dlg.showModal();
        return { el: dlg, close: close };
    }

    function confirmDialog(opts) {
        var handle = openDialog({
            title: opts.title || 'Confirm action',
            content: h('p', {}, opts.message || ''),
            actions: [
                h('button', { type: 'button', class: 'btn btn-ghost', onclick: function () { handle.close(); } }, 'Cancel'),
                h('button', { type: 'button', class: 'btn ' + (opts.danger ? 'btn-danger' : 'btn-primary'),
                    onclick: function () { handle.close(); opts.onConfirm(); } }, opts.confirmLabel || 'Confirm')
            ]
        });
        return handle;
    }

    function focusPageHeading(pageTitle) {
        if (pageTitle) { document.title = pageTitle + ' — TAQ Restaurant'; }
        window.requestAnimationFrame(function () {
            var heading = document.querySelector('main h1');
            if (heading) {
                if (!heading.hasAttribute('tabindex')) { heading.setAttribute('tabindex', '-1'); }
                heading.focus({ preventScroll: true });
            }
        });
    }

    window.UI = {
        h: h, api: api, money: money, when: when, badge: badge, toast: toast,
        skeleton: skeleton, emptyState: emptyState, errorState: errorState,
        openDialog: openDialog, confirmDialog: confirmDialog,
        focusPageHeading: focusPageHeading, hasOpenDialog: function () { return openDialogs > 0; }
    };
})(window);
