/**
 * [M3] Admin Screen A2: Dining Table Layout & Capacity Management (Task 13, <170 lines).
 * Enforces US-ADMIN-02 edge case: busy/reserved tables disable Maintenance & Delete with explanation.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, badge = UI.badge, toast = UI.toast;
    var BUSY_REASON = 'Cannot set maintenance or delete a table with seated guests or an upcoming booking.';

    function isTableBusy(t) {
        return t.status === 'OCCUPIED' || t.status === 'PAYMENT_REQUESTED' || t.status === 'RESERVED';
    }

    function openTableModal(table, onSaved) {
        var alertBox = h('div', {});
        var busy = table ? isTableBusy(table) : false;
        var codeIn = h('input', { id: 'tbl-code', type: 'text', class: 'admin-input', required: true, placeholder: 'e.g. T-11', value: table ? table.tableCode : '' });
        var zoneIn = h('input', { id: 'tbl-zone', type: 'text', class: 'admin-input', placeholder: 'e.g. Tầng 1 or VIP Room', value: table && table.zone ? table.zone : '' });
        var capIn = h('input', { id: 'tbl-cap', type: 'number', class: 'admin-input', min: '1', max: '50', required: true, value: table ? table.capacity : '4' });
        var statusSel = h('select', { id: 'tbl-status', class: 'admin-select', disabled: busy, value: table && table.status === 'MAINTENANCE' ? 'MAINTENANCE' : 'AVAILABLE' },
            h('option', { value: 'AVAILABLE' }, 'Available'),
            h('option', { value: 'MAINTENANCE' }, 'Maintenance'));
        var saveBtn = h('button', { type: 'button', class: 'btn btn-primary' }, table ? 'Save Table' : 'Create Table');

        var dlg = UI.openDialog({
            title: table ? 'Edit Table ' + table.tableCode : 'Add Dining Table',
            content: h('div', {},
                alertBox,
                h('div', { class: 'admin-field' }, h('label', { for: 'tbl-code' }, 'Table Code *'), codeIn),
                h('div', { class: 'admin-field' }, h('label', { for: 'tbl-zone' }, 'Floor / Zone'), zoneIn),
                h('div', { class: 'admin-field' }, h('label', { for: 'tbl-cap' }, 'Seat Capacity (1–50) *'), capIn),
                h('div', { class: 'admin-field' },
                    h('label', { for: 'tbl-status' }, 'Operational Status'),
                    statusSel,
                    busy && h('div', { class: 'guard-note' }, BUSY_REASON))),
            actions: [
                h('button', { type: 'button', class: 'btn btn-ghost', onclick: function () { dlg.close(); } }, 'Cancel'),
                saveBtn
            ]
        });

        saveBtn.addEventListener('click', function () {
            alertBox.replaceChildren();
            var cap = Number(capIn.value);
            if (!codeIn.value.trim() || !(cap >= 1)) {
                alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, 'Table code is required and capacity must be at least 1.'));
                return;
            }
            saveBtn.disabled = true;
            var payload = { tableCode: codeIn.value.trim(), zone: zoneIn.value.trim(), capacity: cap };
            if (!busy) { payload.status = statusSel.value; }
            api(table ? 'PUT' : 'POST', table ? '/admin/tables/' + table.id : '/admin/tables', payload)
                .then(function () { toast(table ? 'Table updated.' : 'Table created.'); dlg.close(); onSaved(); })
                .catch(function (err) { saveBtn.disabled = false; alertBox.replaceChildren(h('div', { class: 'admin-alert', role: 'alert' }, err.message)); });
        });
    }

    function renderTables(container) {
        var listArea = h('div', {}, UI.skeleton(5, 'line'));

        function load() {
            api('GET', '/admin/tables').then(function (tables) {
                if (!tables.length) {
                    listArea.replaceChildren(UI.emptyState('No dining tables configured', 'Add your first physical dining table to start accepting bookings.', '+ Add Dining Table',
                        function () { openTableModal(null, load); }));
                    return;
                }
                listArea.replaceChildren(h('div', { class: 'admin-table-wrap' },
                    h('table', { class: 'admin-table tabular-nums' },
                        h('thead', {}, h('tr', {},
                            h('th', {}, 'Table Code'), h('th', {}, 'Zone'), h('th', {}, 'Capacity'),
                            h('th', {}, 'Current Status'), h('th', {}, 'Actions'))),
                        h('tbody', {}, tables.map(function (t) {
                            var busy = isTableBusy(t);
                            var nextMaint = t.status === 'MAINTENANCE' ? 'AVAILABLE' : 'MAINTENANCE';
                            return h('tr', {},
                                h('td', {}, h('strong', {}, t.tableCode)),
                                h('td', {}, t.zone || '—'),
                                h('td', {}, t.capacity + ' seats'),
                                h('td', {}, badge(t.status)),
                                h('td', {},
                                    h('div', { class: 'row-actions' },
                                        h('button', { type: 'button', class: 'btn btn-ghost btn-sm', onclick: function () { openTableModal(t, load); } }, 'Edit'),
                                        h('button', {
                                            type: 'button', class: 'btn btn-outline btn-sm',
                                            disabled: busy, title: busy ? BUSY_REASON : '',
                                            onclick: function (e) {
                                                e.currentTarget.disabled = true;
                                                api('PUT', '/admin/tables/' + t.id, {
                                                    tableCode: t.tableCode, zone: t.zone, capacity: t.capacity, status: nextMaint
                                                }).then(function () { toast(t.tableCode + ' set to ' + nextMaint + '.'); load(); })
                                                  .catch(function (err) { e.currentTarget.disabled = false; toast(err.message, 'error'); });
                                            }
                                        }, t.status === 'MAINTENANCE' ? 'Set Available' : 'Set Maintenance'),
                                        h('button', {
                                            type: 'button', class: 'btn btn-danger btn-sm',
                                            disabled: busy, title: busy ? BUSY_REASON : '',
                                            onclick: function () {
                                                UI.confirmDialog({
                                                    title: 'Delete Table ' + t.tableCode + '?',
                                                    message: 'Tables with historical orders cannot be hard-deleted (use Set Maintenance instead). Continue?',
                                                    confirmLabel: 'Delete Table', danger: true,
                                                    onConfirm: function () {
                                                        api('DELETE', '/admin/tables/' + t.id).then(function () { toast('Table deleted.'); load(); })
                                                            .catch(function (err) { toast(err.message, 'error'); });
                                                    }
                                                });
                                            }
                                        }, 'Delete')),
                                    busy && h('div', { class: 'guard-note' }, BUSY_REASON)));
                        })))));
            }).catch(function (err) { listArea.replaceChildren(UI.errorState(err.message, load)); });
        }

        container.replaceChildren(
            h('div', { class: 'admin-header' },
                h('h1', { tabindex: '-1' }, 'Dining Table Layout'),
                h('button', { type: 'button', class: 'btn btn-primary btn-sm', onclick: function () { openTableModal(null, load); } }, '+ Add Dining Table')),
            listArea
        );
        load();
    }

    window.AdminViews = window.AdminViews || {};
    window.AdminViews.renderTables = renderTables;
})(window);
