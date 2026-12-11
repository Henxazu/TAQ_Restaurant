/**
 * [M3] Admin Screen A2: Staff Workforce Governance (Task 14, <170 lines).
 * Supports creating/editing ROLE_STAFF accounts and locking/unlocking login access.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, badge = UI.badge, when = UI.when, toast = UI.toast;

    function openStaffModal(staff, onSaved) {
        var alertBox = h('div', {});
        var nameIn = h('input', { id: 'st-name', type: 'text', class: 'admin-input', required: true, value: staff ? staff.fullName : '' });
        var emailIn = h('input', { id: 'st-email', type: 'email', class: 'admin-input', required: true, value: staff ? staff.email : '' });
        var phoneIn = h('input', { id: 'st-phone', type: 'tel', class: 'admin-input', required: true, placeholder: 'Enter phone number', value: staff ? staff.phone : '' });
        var passIn = h('input', {
            id: 'st-pass', type: 'password', class: 'admin-input', required: !staff,
            placeholder: staff ? 'Leave blank to keep current password' : 'Set initial password'
        });
        var saveBtn = h('button', { type: 'button', class: 'btn btn-primary' }, staff ? 'Save Staff Account' : 'Create Staff Account');

        var dlg = UI.openDialog({
            title: staff ? 'Edit Staff — ' + staff.fullName : 'Create Staff Account',
            content: h('div', {},
                alertBox,
                h('div', { class: 'admin-field' }, h('label', { for: 'st-name' }, 'Full Name *'), nameIn),
                h('div', { class: 'admin-field' }, h('label', { for: 'st-email' }, 'Email Address *'), emailIn),
                h('div', { class: 'admin-field' }, h('label', { for: 'st-phone' }, 'Phone Number *'), phoneIn),
                h('div', { class: 'admin-field' },
                    h('label', { for: 'st-pass' }, staff ? 'Reset Password (optional)' : 'Initial Password *'), passIn)),
            actions: [
                h('button', { type: 'button', class: 'btn btn-ghost', onclick: function () { dlg.close(); } }, 'Cancel'),
                saveBtn
            ]
        });

        saveBtn.addEventListener('click', function () {
            alertBox.replaceChildren();
            if (!nameIn.value.trim() || !emailIn.value.trim() || !phoneIn.value.trim() || (!staff && !passIn.value.trim())) {
                alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, 'Please fill in all required staff fields.'));
                return;
            }
            saveBtn.disabled = true;
            var payload = { fullName: nameIn.value.trim(), email: emailIn.value.trim(), phone: phoneIn.value.trim() };
            if (passIn.value.trim()) { payload.password = passIn.value; }
            api(staff ? 'PUT' : 'POST', staff ? '/admin/staff/' + staff.id : '/admin/staff', payload)
                .then(function () { toast(staff ? 'Staff account updated.' : 'Staff account created.'); dlg.close(); onSaved(); })
                .catch(function (err) { saveBtn.disabled = false; alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, err.message)); });
        });
    }

    function renderStaff(container) {
        var listArea = h('div', {}, UI.skeleton(4, 'line'));

        function load() {
            api('GET', '/admin/staff').then(function (list) {
                if (!list.length) {
                    listArea.replaceChildren(UI.emptyState('No staff accounts yet', 'Create an operator account so waiters and cashiers can access Staff POS.', '+ Create Staff Account',
                        function () { openStaffModal(null, load); }));
                    return;
                }
                listArea.replaceChildren(h('div', { class: 'admin-table-wrap' },
                    h('table', { class: 'admin-table tabular-nums' },
                        h('thead', {}, h('tr', {},
                            h('th', {}, 'Full Name'), h('th', {}, 'Email'), h('th', {}, 'Phone'),
                            h('th', {}, 'Created'), h('th', {}, 'Access Status'), h('th', {}, 'Actions'))),
                        h('tbody', {}, list.map(function (s) {
                            return h('tr', {},
                                h('td', {}, h('strong', {}, s.fullName)),
                                h('td', {}, s.email),
                                h('td', {}, s.phone),
                                h('td', {}, when(s.createdAt)),
                                h('td', {}, badge(s.locked ? 'LOCKED' : 'ACTIVE')),
                                h('td', {}, h('div', { class: 'row-actions' },
                                    h('button', { type: 'button', class: 'btn btn-ghost btn-sm', onclick: function () { openStaffModal(s, load); } }, 'Edit'),
                                    h('button', {
                                        type: 'button',
                                        class: 'btn btn-sm ' + (s.locked ? 'btn-success' : 'btn-danger'),
                                        onclick: function () {
                                            var targetLocked = !s.locked;
                                            UI.confirmDialog({
                                                title: (targetLocked ? 'Lock ' : 'Unlock ') + s.fullName + '?',
                                                message: targetLocked
                                                    ? 'Locked staff members cannot sign in or perform Staff POS actions until unlocked.'
                                                    : 'Restore Staff POS sign-in access for ' + s.fullName + '?',
                                                confirmLabel: targetLocked ? 'Lock Account' : 'Unlock Account',
                                                danger: targetLocked,
                                                onConfirm: function () {
                                                    api('PATCH', '/admin/staff/' + s.id + '/lock', { locked: targetLocked })
                                                        .then(function () {
                                                            toast(s.fullName + (targetLocked ? ' locked.' : ' unlocked.'), targetLocked ? 'warning' : 'success');
                                                            load();
                                                        })
                                                        .catch(function (err) { toast(err.message, 'error'); });
                                                }
                                            });
                                        }
                                    }, s.locked ? '🔓 Unlock' : '🔒 Lock'))));
                        })))));
            }).catch(function (err) { listArea.replaceChildren(UI.errorState(err.message, load)); });
        }

        container.replaceChildren(
            h('div', { class: 'admin-header' },
                h('h1', { tabindex: '-1' }, 'Staff Workforce Governance'),
                h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function () { openStaffModal(null, load); } }, '+ Create Staff Account')),
            listArea
        );
        load();
    }

    window.AdminViews = window.AdminViews || {};
    window.AdminViews.renderStaff = renderStaff;
})(window);
