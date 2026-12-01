/**
 * [M3] All-in-One Staff Dashboard polling (10-second interval).
 * Endpoint target: GET /api/v1/staff/dashboard -> ApiResponse<StaffDashboardDto>
 *
 * Usage:
 *   const poller = StaffDashboardPoll.create({
 *     onData: (dashboard) => renderDashboard(dashboard),   // dashboard.tableGrid / pendingReservations / activeOrders / counts
 *     onError: (error) => showBanner(error.message)
 *   });
 *   poller.start();          // first fetch immediately, then every 10s
 *   poller.refreshNow();     // "Refresh Now" button
 *   poller.stop();           // leave the page / sign out
 */
(function (global) {
    'use strict';

    var DEFAULT_INTERVAL_MS = 10000;

    /**
     * @param {{url?: string, intervalMs?: number, onData?: Function, onError?: Function, onTick?: Function}} options
     */
    function create(options) {
        options = options || {};

        var url = options.url || '/api/v1/staff/dashboard';
        var intervalMs = options.intervalMs || DEFAULT_INTERVAL_MS;
        var onData = options.onData || function () {};
        var onError = options.onError || function () {};
        var onTick = options.onTick || function () {};

        var timer = null;
        var secondsLeft = Math.round(intervalMs / 1000);
        var inFlight = false;

        function fetchOnce() {
            if (inFlight) {
                return Promise.resolve(null);
            }
            inFlight = true;
            secondsLeft = Math.round(intervalMs / 1000);
            onTick(secondsLeft);

            return fetch(url, {
                method: 'GET',
                credentials: 'same-origin',
                headers: { Accept: 'application/json' }
            })
                .then(function (response) {
                    if (response.status === 401 || response.status === 403) {
                        throw new Error('Not authorised - sign in as STAFF or ADMIN.');
                    }
                    if (!response.ok) {
                        throw new Error('Dashboard request failed with HTTP ' + response.status + '.');
                    }
                    return response.json();
                })
                .then(function (payload) {
                    if (!payload || payload.success !== true) {
                        throw new Error((payload && payload.message) || 'Dashboard payload was not successful.');
                    }
                    onData(payload.data);
                    return payload.data;
                })
                .catch(function (error) {
                    onError(error);
                    return null;
                })
                .then(function (data) {
                    inFlight = false;
                    return data;
                });
        }

        function start() {
            stop();
            fetchOnce();
            timer = global.setInterval(function () {
                // Do not burn requests while the POS tab is in the background.
                if (global.document && global.document.hidden) {
                    return;
                }
                secondsLeft = secondsLeft > 0 ? secondsLeft - 1 : 0;
                onTick(secondsLeft);
                if (secondsLeft <= 0) {
                    fetchOnce();
                }
            }, 1000);
        }

        function stop() {
            if (timer !== null) {
                global.clearInterval(timer);
                timer = null;
            }
        }

        function refreshNow() {
            return fetchOnce();
        }

        return {
            start: start,
            stop: stop,
            refreshNow: refreshNow,
            isRunning: function () {
                return timer !== null;
            }
        };
    }

    global.StaffDashboardPoll = {
        create: create,
        DEFAULT_INTERVAL_MS: DEFAULT_INTERVAL_MS
    };
})(window);
