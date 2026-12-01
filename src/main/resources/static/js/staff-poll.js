/**
 * [M3] Staff dashboard refresh, every 10 seconds.
 *
 * The server answers with:
 *   { success: true, message: "...", data: { tableGrid, pendingReservations, activeOrders, counts, ... } }
 *
 * How to use it:
 *
 *   var poller = StaffDashboardPoll.create({
 *       onData: function (data) { drawTableGrid(data.tableGrid); },
 *       onError: function (error) { showMessage(error.message); }
 *   });
 *   poller.start();
 *
 * Then "Refresh now" button calls poller.refreshNow().
 */
(function (window) {
    'use strict';

    var EVERY_TEN_SECONDS = 10000;

    function create(options) {
        options = options || {};

        var url = options.url || '/api/v1/staff/dashboard';
        var interval = options.intervalMs || EVERY_TEN_SECONDS;
        var onData = options.onData || function () {};
        var onError = options.onError || function () {};

        var timer = null;
        var busy = false; // true while a request is still running

        function load() {
            // Do not start a second request while the first one is running.
            if (busy) {
                return;
            }
            busy = true;

            fetch(url, {
                method: 'GET',
                headers: { 'Accept': 'application/json' }
            })
                .then(function (response) {
                    if (response.status === 401 || response.status === 403) {
                        throw new Error('Not signed in as STAFF or ADMIN.');
                    }
                    if (!response.ok) {
                        throw new Error('Server answered with code ' + response.status + '.');
                    }
                    return response.json();
                })
                .then(function (body) {
                    if (!body || body.success !== true) {
                        throw new Error((body && body.message) || 'The server did not send the dashboard.');
                    }
                    onData(body.data);
                })
                .catch(function (error) {
                    onError(error);
                })
                .then(function () {
                    busy = false;
                });
        }

        function start() {
            stop();
            load(); // first load immediately
            timer = window.setInterval(load, interval);
        }

        function stop() {
            if (timer !== null) {
                window.clearInterval(timer);
                timer = null;
            }
        }

        return {
            start: start,
            stop: stop,
            refreshNow: load
        };
    }

    window.StaffDashboardPoll = {
        create: create,
        EVERY_TEN_SECONDS: EVERY_TEN_SECONDS
    };
})(window);
