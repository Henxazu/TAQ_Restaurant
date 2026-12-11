/**
 * [M3] Admin Screen A1: Revenue & Top-5 Best-Selling Dishes Analytics (Task 11, <200 lines).
 * Includes Chart.js daily bar chart + accessible daily summary table + offline fallback.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, money = UI.money, toast = UI.toast;
    var activeChart = null;

    function vnDateString(daysOffset) {
        var d = new Date(Date.now() + (daysOffset || 0) * 86400000);
        var parts = new Intl.DateTimeFormat('en-CA', {
            timeZone: 'Asia/Ho_Chi_Minh', year: 'numeric', month: '2-digit', day: '2-digit'
        }).formatToParts(d);
        var map = {};
        parts.forEach(function (p) { map[p.type] = p.value; });
        return map.year + '-' + map.month + '-' + map.day;
    }

    function monthStartVn() {
        return vnDateString(0).slice(0, 8) + '01';
    }

    function destroyChart() {
        if (activeChart) { activeChart.destroy(); activeChart = null; }
    }

    function renderFallbackBars(series) {
        var maxRev = series.reduce(function (m, r) { return Math.max(m, Number(r.revenue || 0)); }, 1);
        return h('div', { class: 'top-dish-list tabular-nums' }, series.map(function (r) {
            var pct = Math.round((Number(r.revenue || 0) / maxRev) * 100);
            return h('div', {},
                h('div', { style: 'display:flex;justify-content:space-between;font-size:13px;' },
                    h('span', {}, r.date), h('strong', {}, money(r.revenue) + ' (' + r.orderCount + ' orders)')),
                h('div', { class: 'top-dish-bar-track' }, h('div', { class: 'top-dish-bar-fill', style: 'width:' + pct + '%;' })));
        }));
    }

    function drawDailyChart(canvas, series) {
        destroyChart();
        if (typeof window.Chart !== 'function') {
            canvas.replaceWith(renderFallbackBars(series));
            return;
        }
        activeChart = new window.Chart(canvas.getContext('2d'), {
            type: 'bar',
            data: {
                labels: series.map(function (d) { return String(d.date).slice(5); }),
                datasets: [{
                    label: 'Paid Revenue (VND)',
                    data: series.map(function (d) { return Number(d.revenue || 0); }),
                    backgroundColor: '#C84B31',
                    borderRadius: 6
                }]
            },
            options: {
                responsive: true,
                maintainAspectRatio: false,
                plugins: { legend: { display: false } },
                scales: { y: { beginAtZero: true } }
            }
        });
    }

    function renderReports(container) {
        destroyChart();
        var preset = '7d';
        var startInput = h('input', { id: 'rep-start', type: 'date', class: 'admin-input', value: vnDateString(-6) });
        var endInput = h('input', { id: 'rep-end', type: 'date', class: 'admin-input', value: vnDateString(0) });
        var bodyBox = h('div', {});
        var presetBox = h('div', { class: 'admin-toolbar-group', role: 'group', 'aria-label': 'Date range presets' });

        function applyPreset(key, s, e) {
            preset = key; startInput.value = s; endInput.value = e;
            renderPresets(); loadReport();
        }

        function renderPresets() {
            var list = [
                ['today', 'Today', vnDateString(0), vnDateString(0)],
                ['7d', 'Last 7 Days', vnDateString(-6), vnDateString(0)],
                ['month', 'This Month', monthStartVn(), vnDateString(0)]
            ];
            presetBox.replaceChildren.apply(presetBox, list.map(function (p) {
                return h('button', {
                    type: 'button', class: 'ui-pill', 'aria-pressed': preset === p[0],
                    onclick: function () { applyPreset(p[0], p[2], p[3]); }
                }, p[1]);
            }));
        }

        function loadReport() {
            if (startInput.value && endInput.value && startInput.value > endInput.value) {
                toast('Start date must be on or before end date.', 'error');
                return;
            }
            destroyChart();
            bodyBox.replaceChildren(UI.skeleton(4));
            var q = '?startDate=' + encodeURIComponent(startInput.value) + '&endDate=' + encodeURIComponent(endInput.value);
            api('GET', '/admin/reports' + q)
                .then(function (rep) {
                    var series = rep.dailyRevenue || [];
                    var top = rep.topDishes || [];
                    var maxQty = top.reduce(function (m, d) { return Math.max(m, d.quantitySold || 0); }, 1);
                    var canvas = h('canvas', {
                        role: 'img',
                        'aria-label': 'Daily paid revenue chart from ' + rep.startDate + ' to ' + rep.endDate
                    });

                    var chartContent = rep.paidOrderCount === 0
                        ? UI.emptyState('No sales data recorded for the selected period', 'Completed counter payments within this date range will appear here.')
                        : h('div', {},
                            h('div', { class: 'chart-box' }, canvas),
                            h('details', { style: 'margin-top:12px;' },
                                h('summary', { class: 'text-secondary', style: 'cursor:pointer;font-weight:600;font-size:13px;' },
                                    'View Accessible Daily Breakdown Table (' + series.length + ' days)'),
                                h('div', { class: 'admin-table-wrap', style: 'margin-top:8px;' },
                                    h('table', { class: 'admin-table tabular-nums' },
                                        h('thead', {}, h('tr', {}, h('th', {}, 'Date'), h('th', {}, 'Paid Orders'), h('th', {}, 'Revenue'))),
                                        h('tbody', {}, series.map(function (d) {
                                            return h('tr', {}, h('td', {}, d.date), h('td', {}, String(d.orderCount)), h('td', {}, money(d.revenue)));
                                        }))))));

                    var topContent = !top.length
                        ? UI.emptyState('No dishes sold yet', 'Top-selling items will rank here once orders are paid.')
                        : h('div', { class: 'top-dish-list tabular-nums' }, top.map(function (d) {
                            var pct = Math.round(((d.quantitySold || 0) / maxQty) * 100);
                            return h('div', { class: 'top-dish-row' },
                                d.imageUrl ? h('img', { class: 'top-dish-thumb', src: d.imageUrl, alt: d.name })
                                           : h('div', { class: 'top-dish-thumb', 'aria-hidden': 'true' }),
                                h('div', {},
                                    h('div', { style: 'display:flex;justify-content:space-between;gap:8px;font-size:14px;' },
                                        h('strong', {}, d.name), h('span', { class: 'text-secondary' }, d.quantitySold + ' sold')),
                                    h('div', { class: 'top-dish-bar-track' }, h('div', { class: 'top-dish-bar-fill', style: 'width:' + pct + '%;' })),
                                    h('div', { class: 'text-secondary', style: 'font-size:12px;' }, money(d.revenue))));
                        }));

                    bodyBox.replaceChildren(
                        h('section', { class: 'kpi-grid tabular-nums', 'aria-label': 'Key performance indicators' },
                            h('div', { class: 'kpi-card highlight' }, h('div', { class: 'kpi-label' }, 'Total Paid Revenue'), h('div', { class: 'kpi-value' }, money(rep.totalRevenue))),
                            h('div', { class: 'kpi-card' }, h('div', { class: 'kpi-label' }, 'Completed Orders (PAID)'), h('div', { class: 'kpi-value' }, String(rep.paidOrderCount))),
                            h('div', { class: 'kpi-card' }, h('div', { class: 'kpi-label' }, 'Cancelled / Rejected Bookings'), h('div', { class: 'kpi-value' }, String(rep.cancelledBookingCount))),
                            h('div', { class: 'kpi-card' }, h('div', { class: 'kpi-label' }, 'Average Order Value (AOV)'), h('div', { class: 'kpi-value' }, money(rep.averageOrderValue)))),
                        h('div', { class: 'reports-split' },
                            h('section', { class: 'admin-panel' }, h('h2', {}, 'Daily Revenue (' + rep.startDate + ' → ' + rep.endDate + ')'), chartContent),
                            h('section', { class: 'admin-panel' }, h('h2', {}, 'Top 5 Best-Selling Dishes'), topContent))
                    );

                    if (rep.paidOrderCount > 0) { drawDailyChart(canvas, series); }
                })
                .catch(function (err) {
                    bodyBox.replaceChildren(UI.errorState(err.message, loadReport));
                });
        }

        renderPresets();
        container.replaceChildren(
            h('div', { class: 'admin-header' }, h('h1', { tabindex: '-1' }, 'Revenue & Performance Analytics')),
            h('form', {
                class: 'admin-toolbar',
                onsubmit: function (e) { e.preventDefault(); preset = 'custom'; renderPresets(); loadReport(); }
            },
                presetBox,
                h('div', { class: 'admin-toolbar-group' },
                    h('label', { for: 'rep-start', class: 'text-secondary', style: 'font-weight:600;font-size:13px;' }, 'From'), startInput,
                    h('label', { for: 'rep-end', class: 'text-secondary', style: 'font-weight:600;font-size:13px;' }, 'To'), endInput,
                    h('button', { type: 'submit', class: 'btn btn-primary btn-sm' }, 'Apply Filter'))),
            bodyBox
        );
        loadReport();
    }

    window.AdminViews = window.AdminViews || {};
    window.AdminViews.renderReports = renderReports;
})(window);
