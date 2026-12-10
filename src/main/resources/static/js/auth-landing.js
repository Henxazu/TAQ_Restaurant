/**
 * Accessible Sign In & Customer Registration landing page (/).
 * Redirects authenticated users to their role portal (or saved customer return URL).
 */
(function () {
    'use strict';

    var h = window.UI.h;
    var api = window.UI.api;
    var main = document.getElementById('auth-main');

    function destinationFor(user) {
        if (user.role === 'ROLE_CUSTOMER') {
            try {
                var saved = sessionStorage.getItem('taq_return_url');
                if (saved && saved.charAt(0) === '/' && saved.charAt(1) !== '/' && saved.charAt(1) !== '\\') {
                    sessionStorage.removeItem('taq_return_url');
                    return saved;
                }
            } catch (e) { /* ignore storage error */ }
        }
        if (user.redirectUrl) { return user.redirectUrl; }
        if (user.role === 'ROLE_ADMIN') { return '/admin/dashboard'; }
        if (user.role === 'ROLE_STAFF') { return '/staff/dashboard'; }
        return '/menu';
    }

    function makeField(id, labelText, type, placeholder, autocomplete) {
        var input = h('input', {
            id: id, name: id, type: type, required: true,
            placeholder: placeholder || '', autocomplete: autocomplete || 'off'
        });
        var wrap = h('div', { class: 'field' }, h('label', { for: id }, labelText), input);
        return { wrap: wrap, input: input };
    }

    function buildLoginCard() {
        var alertBox = h('div', {});
        var emailF = makeField('login-identifier', 'Email or Phone Number', 'text', 'customer@taq.vn or 0900000004', 'username');
        var passF = makeField('login-password', 'Password', 'password', 'Enter your password', 'current-password');
        var submitBtn = h('button', { type: 'submit', class: 'btn btn-primary' }, 'Sign In');

        var formEl = h('form', {
            class: 'auth-card',
            onsubmit: function (e) {
                e.preventDefault();
                alertBox.replaceChildren();
                emailF.input.removeAttribute('aria-invalid');
                passF.input.removeAttribute('aria-invalid');
                submitBtn.disabled = true;
                submitBtn.textContent = 'Signing in...';

                api('POST', '/auth/login', {
                    email: emailF.input.value.trim(),
                    password: passF.input.value
                }).then(function (user) {
                    window.location.assign(destinationFor(user));
                }).catch(function (err) {
                    passF.input.value = '';
                    emailF.input.setAttribute('aria-invalid', 'true');
                    alertBox.replaceChildren(h('div', { class: 'form-alert', role: 'alert' }, err.message));
                }).then(function () {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Sign In';
                });
            }
        },
            h('h2', {}, 'Sign In'),
            alertBox,
            emailF.wrap,
            passF.wrap,
            submitBtn
        );
        return { card: formEl, prefillEmail: function (mail) { emailF.input.value = mail; passF.input.focus(); } };
    }

    function buildRegisterCard(onRegistered) {
        var alertBox = h('div', {});
        var nameF = makeField('reg-name', 'Full Name', 'text', 'Nguyen An', 'name');
        var emailF = makeField('reg-email', 'Email Address', 'email', 'you@example.com', 'email');
        var phoneF = makeField('reg-phone', 'Phone Number (10 digits)', 'tel', '0901234567', 'tel');
        var passF = makeField('reg-password', 'Password (min 6 chars, letter + number)', 'password', 'At least 6 characters', 'new-password');
        var confirmF = makeField('reg-confirm', 'Confirm Password', 'password', 'Re-enter password', 'new-password');
        var submitBtn = h('button', { type: 'submit', class: 'btn btn-outline' }, 'Create Customer Account');

        return h('form', {
            class: 'auth-card',
            onsubmit: function (e) {
                e.preventDefault();
                alertBox.replaceChildren();
                [nameF, emailF, phoneF, passF, confirmF].forEach(function (f) { f.input.removeAttribute('aria-invalid'); });
                submitBtn.disabled = true;
                submitBtn.textContent = 'Creating account...';

                var submittedEmail = emailF.input.value.trim();
                api('POST', '/auth/register', {
                    fullName: nameF.input.value.trim(),
                    email: submittedEmail,
                    phone: phoneF.input.value.trim(),
                    password: passF.input.value,
                    confirmPassword: confirmF.input.value
                }).then(function () {
                    passF.input.value = '';
                    confirmF.input.value = '';
                    alertBox.replaceChildren(h('div', { class: 'form-success', role: 'status' },
                        'Account created successfully. Please sign in to continue.'));
                    onRegistered(submittedEmail);
                }).catch(function (err) {
                    passF.input.value = '';
                    confirmF.input.value = '';
                    if (err.fields) {
                        if (err.fields.fullName) { nameF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.email) { emailF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.phone) { phoneF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.password) { passF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.confirmPassword) { confirmF.input.setAttribute('aria-invalid', 'true'); }
                    }
                    alertBox.replaceChildren(h('div', { class: 'form-alert', role: 'alert' }, err.message));
                }).then(function () {
                    submitBtn.disabled = false;
                    submitBtn.textContent = 'Create Customer Account';
                });
            }
        },
            h('h2', {}, 'Create Customer Account'),
            alertBox,
            nameF.wrap,
            emailF.wrap,
            phoneF.wrap,
            passF.wrap,
            confirmF.wrap,
            submitBtn
        );
    }

    function render() {
        var login = buildLoginCard();
        var register = buildRegisterCard(login.prefillEmail);
        main.replaceChildren(
            h('section', { class: 'auth-intro' },
                h('h1', { tabindex: '-1' }, 'Welcome to TAQ Restaurant'),
                h('p', { class: 'text-secondary' },
                    'Book your table ahead, pre-order your favorite dishes, or sign in to the Staff & Admin portals.')),
            h('div', { class: 'auth-grid' }, login.card, register)
        );
    }

    api('GET', '/auth/me')
        .then(function (user) {
            if (user && user.role) {
                window.location.replace(destinationFor(user));
                return;
            }
            render();
        })
        .catch(function () { render(); });
})();
