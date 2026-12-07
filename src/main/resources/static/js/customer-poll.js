/**
 * [M2] Customer Active Dine-in Order Polling (10-second interval)
 * Endpoint target: GET /api/v1/customer/orders/active  -> ApiResponse<OrderPollDto>
 */
(function (window) {
    'use strict';

    function create(options) {
        var timer = null;
        var busy = false;

        function load() {
            if (busy) {
                return;
            }
            busy = true;
            fetch('/api/v1/customer/orders/active', { headers: { Accept: 'application/json' } })
                .then(function (response) { return response.json(); })
                .then(function (body) {
                    if (!body.success) {
                        throw new Error(body.message);
                    }
                    options.onData(body.data || null);
                })
                .catch(options.onError)
                .then(function () { busy = false; });
        }

        function stop() {
            window.clearInterval(timer);
        }

        return {
            start: function () { stop(); load(); timer = window.setInterval(load, 10000); },
            stop: stop,
            refreshNow: load
        };
    }

    window.CustomerOrderPoll = { create: create };
})(window);
