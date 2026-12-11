/**
 * Accessible Sign In & Customer Registration landing page (/, <200 lines).
 * Clean labels without upfront condition hints; shows alert when inputs violate conditions.
 */
(function () {
    'use strict';

    var h = window.UI.h, api = window.UI.api, toast = window.UI.toast;
    var main = document.getElementById('auth-main');
    var mode = window.location.hash === '#register' ? 'register' : 'login';
    var cardSlot = null, loginView = null, registerView = null;

    var EMAIL_RE = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
    var PHONE_RE = /^0\d{9}$/;
    var PASS_RE = /^(?=.*[A-Za-z])(?=.*\d)\S{6,100}$/;

    function destinationFor(user) {
        if (user.role === 'ROLE_CUSTOMER') {
            try {
                var saved = sessionStorage.getItem('taq_return_url');
                if (saved && saved.charAt(0) === '/' && saved.charAt(1) !== '/' && saved.charAt(1) !== '\\') {
                    sessionStorage.removeItem('taq_return_url');
                    return saved;
                }
            } catch (e) { /* ignore */ }
        }
        if (user.redirectUrl) { return user.redirectUrl; }
        return user.role === 'ROLE_ADMIN' ? '/admin/dashboard' : (user.role === 'ROLE_STAFF' ? '/staff/dashboard' : '/menu');
    }

    function makeField(id, labelText, type, placeholder, autocomplete) {
        var input = h('input', {
            id: id, name: id, type: type,
            placeholder: placeholder || '', autocomplete: autocomplete || 'off'
        });
        return { wrap: h('div', { class: 'field' }, h('label', { for: id }, labelText), input), input: input };
    }

    function showFormAlert(alertBox, messages) {
        var list = Array.isArray(messages) ? messages : [messages];
        alertBox.replaceChildren(h('div', { class: 'form-alert', role: 'alert' },
            list.length === 1 ? list[0] : h('ul', { style: 'margin:0;padding-left:18px;' },
                list.map(function (m) { return h('li', {}, m); }))));
        toast(list[0], 'error');
    }

    function switchMode(nextMode, focusFirst) {
        mode = nextMode === 'register' ? 'register' : 'login';
        if (window.history && window.history.replaceState) {
            window.history.replaceState(null, '', mode === 'register' ? '#register' : '#login');
        }
        document.title = (mode === 'register' ? 'Create Account' : 'Sign In') + ' — TAQ Restaurant';
        if (!cardSlot) { return; }
        cardSlot.replaceChildren(mode === 'register' ? registerView.card : loginView.card);
        if (focusFirst !== false) { (mode === 'register' ? registerView.focusFirst : loginView.focusFirst)(); }
    }

    function buildLoginCard() {
        var alertBox = h('div', {});
        var emailF = makeField('login-identifier', 'Email or Phone Number', 'text', 'Enter your email or phone number', 'username');
        var passF = makeField('login-password', 'Password', 'password', 'Enter your password', 'current-password');
        var submitBtn = h('button', { type: 'submit', class: 'btn btn-primary btn-full' }, 'Sign In');

        var formEl = h('form', {
            class: 'auth-card', novalidate: true,
            onsubmit: function (e) {
                e.preventDefault();
                alertBox.replaceChildren();
                emailF.input.removeAttribute('aria-invalid');
                passF.input.removeAttribute('aria-invalid');
                if (!emailF.input.value.trim() || !passF.input.value) {
                    if (!emailF.input.value.trim()) { emailF.input.setAttribute('aria-invalid', 'true'); }
                    if (!passF.input.value) { passF.input.setAttribute('aria-invalid', 'true'); }
                    showFormAlert(alertBox, 'Please enter both your email/phone number and password.');
                    return;
                }
                submitBtn.disabled = true; submitBtn.textContent = 'Signing in...';

                api('POST', '/auth/login', { email: emailF.input.value.trim(), password: passF.input.value })
                    .then(function (user) { window.location.assign(destinationFor(user)); })
                    .catch(function (err) {
                        passF.input.value = '';
                        emailF.input.setAttribute('aria-invalid', 'true');
                        showFormAlert(alertBox, err.message);
                    })
                    .then(function () { submitBtn.disabled = false; submitBtn.textContent = 'Sign In'; });
            }
        },
            h('h2', {}, 'Sign In'), alertBox, emailF.wrap, passF.wrap, submitBtn,
            h('div', { class: 'auth-switch' },
                h('p', {}, 'New to TAQ Restaurant?'),
                h('button', {
                    type: 'button', class: 'btn btn-outline btn-full',
                    onclick: function () { alertBox.replaceChildren(); switchMode('register', true); }
                }, 'Create Customer Account'))
        );

        return {
            card: formEl,
            focusFirst: function () { emailF.input.focus(); },
            showRegisteredSuccess: function (mail) {
                emailF.input.value = mail; passF.input.value = '';
                alertBox.replaceChildren(h('div', { class: 'form-success', role: 'status' },
                    'Account created successfully! Please sign in to continue.'));
                passF.input.focus();
            }
        };
    }

    function buildRegisterCard(onRegistered) {
        var alertBox = h('div', {});
        var nameF = makeField('reg-name', 'Full Name', 'text', 'Enter your full name', 'name');
        var emailF = makeField('reg-email', 'Email Address', 'email', 'Enter your email address', 'email');
        var phoneF = makeField('reg-phone', 'Phone Number', 'tel', 'Enter your phone number', 'tel');
        var passF = makeField('reg-password', 'Password', 'password', 'Create a password', 'new-password');
        var confirmF = makeField('reg-confirm', 'Confirm Password', 'password', 'Re-enter your password', 'new-password');
        var submitBtn = h('button', { type: 'submit', class: 'btn btn-primary btn-full' }, 'Create Customer Account');
        var fields = [nameF, emailF, phoneF, passF, confirmF];

        function validateRegistration() {
            var errors = [];
            var name = nameF.input.value.trim(), mail = emailF.input.value.trim(), tel = phoneF.input.value.trim();
            var pwd = passF.input.value, cfm = confirmF.input.value;
            if (!name || name.length > 100) { nameF.input.setAttribute('aria-invalid', 'true'); errors.push('Full name is required (max 100 characters).'); }
            if (!EMAIL_RE.test(mail) || mail.length > 120) { emailF.input.setAttribute('aria-invalid', 'true'); errors.push('Please enter a valid email address (e.g., user@example.com).'); }
            if (!PHONE_RE.test(tel)) { phoneF.input.setAttribute('aria-invalid', 'true'); errors.push('Phone number must be exactly 10 digits starting with 0 (e.g., 0901234567).'); }
            if (!PASS_RE.test(pwd)) { passF.input.setAttribute('aria-invalid', 'true'); errors.push('Password must be at least 6 characters, include at least one letter and one number, and contain no spaces.'); }
            if (!cfm || pwd !== cfm) { confirmF.input.setAttribute('aria-invalid', 'true'); errors.push('Password and confirm password do not match.'); }
            return errors;
        }

        var formEl = h('form', {
            class: 'auth-card', novalidate: true,
            onsubmit: function (e) {
                e.preventDefault();
                alertBox.replaceChildren();
                fields.forEach(function (f) { f.input.removeAttribute('aria-invalid'); });
                var clientErrors = validateRegistration();
                if (clientErrors.length > 0) {
                    showFormAlert(alertBox, clientErrors);
                    return;
                }
                submitBtn.disabled = true; submitBtn.textContent = 'Creating account...';
                var submittedEmail = emailF.input.value.trim();

                api('POST', '/auth/register', {
                    fullName: nameF.input.value.trim(), email: submittedEmail,
                    phone: phoneF.input.value.trim(), password: passF.input.value, confirmPassword: confirmF.input.value
                }).then(function () {
                    fields.forEach(function (f) { f.input.value = ''; });
                    alertBox.replaceChildren();
                    onRegistered(submittedEmail);
                }).catch(function (err) {
                    passF.input.value = ''; confirmF.input.value = '';
                    if (err.fields) {
                        if (err.fields.fullName) { nameF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.email) { emailF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.phone) { phoneF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.password) { passF.input.setAttribute('aria-invalid', 'true'); }
                        if (err.fields.confirmPassword) { confirmF.input.setAttribute('aria-invalid', 'true'); }
                    }
                    showFormAlert(alertBox, err.fields ? Object.values(err.fields) : err.message);
                }).then(function () { submitBtn.disabled = false; submitBtn.textContent = 'Create Customer Account'; });
            }
        },
            h('h2', {}, 'Create Customer Account'), alertBox,
            nameF.wrap, emailF.wrap, phoneF.wrap, passF.wrap, confirmF.wrap, submitBtn,
            h('div', { class: 'auth-switch' },
                h('p', {}, 'Already have an account?'),
                h('button', {
                    type: 'button', class: 'btn btn-outline btn-full',
                    onclick: function () { alertBox.replaceChildren(); switchMode('login', true); }
                }, 'Back to Sign In'))
        );

        return { card: formEl, focusFirst: function () { nameF.input.focus(); } };
    }

    function render() {
        loginView = buildLoginCard();
        registerView = buildRegisterCard(function (registeredEmail) {
            switchMode('login', false);
            loginView.showRegisteredSuccess(registeredEmail);
        });
        cardSlot = h('div', {});
        main.replaceChildren(
            h('section', { class: 'auth-intro' },
                h('h1', { tabindex: '-1' }, 'Welcome to TAQ Restaurant'),
                h('p', { class: 'text-secondary' }, 'Book your table ahead, pre-order your favorite dishes, or sign in to the Staff & Admin portals.')),
            cardSlot
        );
        switchMode(mode, false);
    }

    window.addEventListener('hashchange', function () {
        var next = window.location.hash === '#register' ? 'register' : 'login';
        if (cardSlot && next !== mode) { switchMode(next, true); }
    });

    api('GET', '/auth/me')
        .then(function (user) {
            if (user && user.role) { window.location.replace(destinationFor(user)); return; }
            render();
        })
        .catch(function () { render(); });
})();
