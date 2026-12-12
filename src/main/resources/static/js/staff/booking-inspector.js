/**
 * [M3] Staff POS right inspector for RES_PENDING and RES_CONFIRMED bookings (<200 lines).
 * Preserves draft table chip & reject reason across 10s background polls.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, badge = UI.badge, money = UI.money, when = UI.when, toast = UI.toast;
    var draft = { bookingId: null, guestCount: null, selectedTableId: null, assignable: null, rejectOpen: false, rejectReason: '' };

    function resetDraft() {
        draft.bookingId = null; draft.assignable = null; draft.selectedTableId = null;
        draft.rejectOpen = false; draft.rejectReason = '';
    }

    function renderPreOrderItems(booking) {
        var items = booking.preOrderItems || [];
        if (!items.length) {
            return h('p', { class: 'text-secondary' }, 'No pre-ordered dishes (guest will order at table).');
        }
        return h('div', { class: 'item-group tabular-nums' }, items.map(function (it) {
            return h('div', { class: 'item-row PENDING' },
                h('span', {}, h('strong', {}, it.quantity + '× '), it.name),
                h('strong', {}, money(it.lineTotal)));
        }));
    }

    function renderBookingInspector(container, booking, callbacks) {
        if (draft.bookingId !== booking.id || draft.guestCount !== booking.guestCount) {
            draft = { bookingId: booking.id, guestCount: booking.guestCount, selectedTableId: null, assignable: null, rejectOpen: false, rejectReason: '' };
        }
        if (booking.status === 'RES_PENDING' && draft.assignable === null) {
            draft.assignable = [];
            api('GET', '/staff/tables/assignable?guestCount=' + booking.guestCount).then(function (tables) {
                if (draft.bookingId === booking.id) {
                    draft.assignable = tables || [];
                    if (!draft.selectedTableId && draft.assignable.length) { draft.selectedTableId = draft.assignable[0].id; }
                    renderBookingInspector(container, booking, callbacks);
                }
            }).catch(function (err) { toast(err.message, 'error'); });
        }

        var details = h('dl', { class: 'insp-dl tabular-nums' },
            h('div', {}, h('dt', {}, 'Guest'), h('dd', {}, booking.customerName)),
            h('div', {}, h('dt', {}, 'Phone'), h('dd', {}, booking.customerPhone || '—')),
            h('div', {}, h('dt', {}, 'Arrival Time'), h('dd', {}, when(booking.reservationDateTime))),
            h('div', {}, h('dt', {}, 'Party Size'), h('dd', {}, booking.guestCount + ' guests')),
            booking.assignedTableCode && h('div', {}, h('dt', {}, 'Assigned Table'), h('dd', {}, booking.assignedTableCode)),
            booking.specialNotes && h('div', {}, h('dt', {}, 'Special Notes'), h('dd', {}, booking.specialNotes))
        );

        var actionBlock = null;
        if (booking.status === 'RES_PENDING') {
            var chips = (draft.assignable || []).length
                ? h('div', { class: 'chip-grid' }, draft.assignable.map(function (t) {
                    return h('button', {
                        type: 'button', class: 'ui-pill tabular-nums', 'aria-pressed': draft.selectedTableId === t.id,
                        onclick: function () { draft.selectedTableId = t.id; renderBookingInspector(container, booking, callbacks); }
                    }, t.tableCode + ' (' + t.capacity + ' seats' + (t.zone ? ' • ' + t.zone : '') + ')');
                }))
                : h('p', { class: 'text-secondary' }, 'No free table currently fits ' + booking.guestCount + ' guests.');

            var rejectBox = draft.rejectOpen && h('div', { class: 'insp-field' },
                h('label', { for: 'reject-reason-input' }, 'Rejection Reason *'),
                h('textarea', {
                    id: 'reject-reason-input', rows: '2', value: draft.rejectReason,
                    placeholder: 'e.g. Fully booked for requested time slot',
                    oninput: function (e) { draft.rejectReason = e.target.value; }
                }),
                h('div', { class: 'insp-actions' },
                    h('button', {
                        type: 'button', class: 'btn btn-danger btn-sm',
                        onclick: function (e) {
                            if (!draft.rejectReason.trim()) { toast('Please enter a rejection reason.', 'error'); return; }
                            e.currentTarget.disabled = true;
                            api('POST', '/staff/reservations/' + booking.id + '/reject', { reason: draft.rejectReason.trim() })
                                .then(function () { resetDraft(); toast('Booking #' + booking.id + ' rejected.', 'warning'); callbacks.onUpdated(null, null); })
                                .catch(function (err) { e.currentTarget.disabled = false; toast(err.message, 'error'); });
                        }
                    }, 'Confirm Reject'),
                    h('button', {
                        type: 'button', class: 'btn btn-ghost btn-sm',
                        onclick: function () { draft.rejectOpen = false; renderBookingInspector(container, booking, callbacks); }
                    }, 'Cancel'))
            );

            actionBlock = h('div', { class: 'insp-section' },
                h('h3', {}, 'Assign Physical Table (≥ ' + booking.guestCount + ' seats)'),
                chips,
                h('div', { class: 'insp-actions' },
                    h('button', {
                        type: 'button', class: 'btn btn-success', disabled: !draft.selectedTableId,
                        onclick: function (e) {
                            e.currentTarget.disabled = true;
                            api('POST', '/staff/reservations/' + booking.id + '/assign', { tableId: draft.selectedTableId })
                                .then(function (res) { resetDraft(); toast('Assigned ' + (res.assignedTableCode || 'table') + ' to ' + booking.customerName); callbacks.onUpdated(res.assignedTableId, res.id); })
                                .catch(function (err) { e.currentTarget.disabled = false; toast(err.message, 'error'); draft.assignable = null; callbacks.refresh(); });
                        }
                    }, '✓ Approve & Assign Table'),
                    h('button', {
                        type: 'button', class: 'btn btn-danger',
                        onclick: function () { draft.rejectOpen = true; renderBookingInspector(container, booking, callbacks); }
                    }, '✕ Reject Booking')),
                rejectBox
            );
        } else if (booking.status === 'RES_CONFIRMED') {
            actionBlock = h('div', { class: 'insp-actions' },
                h('button', {
                    type: 'button', class: 'btn btn-success',
                    onclick: function (e) {
                        e.currentTarget.disabled = true;
                        api('POST', '/staff/reservations/' + booking.id + '/check-in')
                            .then(function () { resetDraft(); toast('Checked in ' + booking.customerName + ' at ' + (booking.assignedTableCode || 'table') + '!'); callbacks.onUpdated(booking.assignedTableId, null); })
                            .catch(function (err) { e.currentTarget.disabled = false; toast(err.message, 'error'); });
                    }
                }, '✓ Check In Guest & Open Table'),
                h('button', {
                    type: 'button', class: 'btn btn-outline',
                    onclick: function () {
                        UI.confirmDialog({
                            title: 'Mark Booking as No-Show?',
                            message: 'Mark booking #' + booking.id + ' as No-Show, cancel any pre-order, and release ' + (booking.assignedTableCode || 'the table') + '?',
                            confirmLabel: 'Mark No-Show', danger: true,
                            onConfirm: function () {
                                api('POST', '/staff/reservations/' + booking.id + '/no-show')
                                    .then(function () { resetDraft(); toast('Booking marked as No-Show; table released.', 'warning'); callbacks.onUpdated(null, null); })
                                    .catch(function (err) { toast(err.message, 'error'); });
                            }
                        });
                    }
                }, 'Mark No-Show')
            );
        }

        container.replaceChildren(
            h('div', { class: 'insp-header' },
                h('div', {},
                    h('h2', {}, 'Booking #' + booking.id),
                    h('span', { class: 'insp-sub' }, booking.customerName)),
                badge(booking.status)),
            details,
            h('div', { class: 'insp-section' },
                h('h3', {}, 'Pre-ordered Dishes (' + (booking.preOrderItemCount || 0) + ')'),
                renderPreOrderItems(booking)),
            actionBlock
        );
    }

    window.StaffViews = window.StaffViews || {};
    window.StaffViews.renderBookingInspector = renderBookingInspector;
})(window);
