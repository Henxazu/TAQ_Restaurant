/**
 * [M3] Staff POS left panel: 5-state Table_Map_Node grid and Bookings Queue list.
 */
(function (window) {
    'use strict';

    var h = window.UI.h;
    var badge = window.UI.badge;
    var money = window.UI.money;
    var when = window.UI.when;
    var emptyState = window.UI.emptyState;

    function findConfirmedForTable(table, bookings) {
        if (table.guestName) {
            return { customerName: table.guestName, reservationDateTime: table.reservationTime };
        }
        var list = bookings || [];
        for (var i = 0; i < list.length; i++) {
            if (list[i].status === 'RES_CONFIRMED' && list[i].assignedTableId === table.id) {
                return list[i];
            }
        }
        return null;
    }

    function tileMetaText(table, bookings) {
        if (table.status === 'AVAILABLE') {
            return 'Ready for guests';
        }
        if (table.status === 'MAINTENANCE') {
            return 'Temporarily unavailable';
        }
        if (table.status === 'RESERVED') {
            var bk = findConfirmedForTable(table, bookings);
            if (bk) {
                var timeOnly = bk.reservationDateTime ? String(bk.reservationDateTime).replace('T', ' ').slice(5, 16) : '';
                return 'Guest: ' + bk.customerName + (timeOnly ? ' • ' + timeOnly : '');
            }
            return 'Reserved for upcoming guest';
        }
        var mins = table.occupiedMinutes !== null && table.occupiedMinutes !== undefined ? table.occupiedMinutes : 0;
        var total = money(table.currentTotal || 0);
        var pending = table.pendingItemCount ? ' • ' + table.pendingItemCount + ' preparing' : '';
        return mins + ' min • ' + total + pending;
    }

    function renderTableGrid(tables, bookings, selectedTableId, onSelectTable, onResetFilter) {
        if (!tables || !tables.length) {
            return emptyState(
                onResetFilter ? 'No tables match this status filter' : 'No tables in this zone',
                onResetFilter ? 'Clear the status filter to view all dining tables.' : 'Select another zone filter or configure tables in Admin.',
                onResetFilter ? 'Show All Tables' : null,
                onResetFilter
            );
        }
        return h('div', { class: 'table-grid' }, tables.map(function (t) {
            var isSelected = selectedTableId === t.id;
            return h('button', {
                type: 'button',
                class: 'table-tile tabular-nums ' + t.status,
                'aria-pressed': isSelected,
                'aria-label': 'Table ' + t.tableCode + ', ' + t.capacity + ' seats, ' + t.status.replace(/_/g, ' '),
                onclick: function () { onSelectTable(t); }
            },
                h('div', {},
                    h('div', { class: 'tile-top' },
                        h('span', { class: 'tile-code' }, t.tableCode),
                        h('span', { class: 'tile-seats' }, t.capacity + ' seats')),
                    t.zone && h('div', { class: 'tile-zone' }, t.zone)),
                h('div', { class: 'tile-badge-row' }, badge(t.status)),
                h('div', { class: 'tile-meta' }, tileMetaText(t, bookings))
            );
        }));
    }

    function renderBookingQueue(bookings, selectedReservationId, onSelectBooking, onResetFilter) {
        if (!bookings || !bookings.length) {
            return emptyState(
                onResetFilter ? 'No bookings match this filter' : 'No pending or upcoming bookings',
                onResetFilter ? 'Show the full queue to inspect other reservations.' : 'New online table reservations appear here automatically every 10 seconds.',
                onResetFilter ? 'Show All Queue' : null,
                onResetFilter
            );
        }
        return h('div', { class: 'booking-list' }, bookings.map(function (b) {
            var isSelected = selectedReservationId === b.id;
            var preSummary = b.preOrderItemCount > 0
                ? b.preOrderItemCount + ' pre-ordered dishes (' + money(b.preOrderTotal) + ')'
                : 'Table-only booking';
            return h('button', {
                type: 'button',
                class: 'booking-card tabular-nums',
                'aria-pressed': isSelected,
                onclick: function () { onSelectBooking(b); }
            },
                h('div', { class: 'booking-card-top' },
                    h('strong', {}, '#' + b.id + ' • ' + b.customerName + ' (' + b.guestCount + ' guests)'),
                    badge(b.status)),
                h('div', { class: 'booking-card-meta' },
                    'Arrival: ' + when(b.reservationDateTime)
                    + (b.assignedTableCode ? ' • Table: ' + b.assignedTableCode : '')
                    + ' • ' + preSummary),
                b.specialNotes && h('div', { class: 'booking-card-note' }, 'Note: ' + b.specialNotes)
            );
        }));
    }

    window.StaffViews = window.StaffViews || {};
    window.StaffViews.renderTableGrid = renderTableGrid;
    window.StaffViews.renderBookingQueue = renderBookingQueue;
})(window);
