/**
 * [M1] Customer Personal Profile & Change Password view (#profile — Task 15, <135 lines).
 * Bound to GET/PUT /api/v1/auth/profile and PUT /api/v1/auth/password.
 */
(function (window) {
    'use strict';

    var UI = window.UI, h = UI.h, api = UI.api, toast = UI.toast;

    function makeInput(id, label, type, value, readOnly) {
        var input = h('input', { id: id, type: type, value: value || '', readOnly: Boolean(readOnly), required: !readOnly });
        return { wrap: h('div', { class: 'cust-field' }, h('label', { for: id }, label), input), input: input };
    }

    function alertBanner(msg) {
        return h('div', {
            role: 'alert',
            style: 'padding:10px 12px;margin-bottom:12px;border-radius:var(--radius-md);background:var(--status-item-cancelled-bg);border:1px solid var(--status-item-cancelled-border);color:var(--status-item-cancelled-text);font-size:13px;font-weight:600;'
        }, msg);
    }

    function renderProfile(container, ctx) {
        container.replaceChildren(
            h('div', { class: 'cust-page-head' }, h('h1', { tabindex: '-1' }, 'My Account & Profile')),
            UI.skeleton(2)
        );

        api('GET', '/auth/profile')
            .then(function (prof) {
                var profAlert = h('div', {});
                var emailF = makeInput('prof-email', 'Email Address (read-only)', 'email', prof.email, true);
                var nameF = makeInput('prof-name', 'Full Name', 'text', prof.fullName, false);
                var phoneF = makeInput('prof-phone', 'Phone Number', 'tel', prof.phone, false);
                var saveProfBtn = h('button', { type: 'submit', class: 'btn btn-primary' }, 'Save Profile');

                var profileForm = h('form', {
                    class: 'cust-card',
                    onsubmit: function (e) {
                        e.preventDefault();
                        profAlert.replaceChildren();
                        saveProfBtn.disabled = true;
                        api('PUT', '/auth/profile', {
                            fullName: nameF.input.value.trim(),
                            phone: phoneF.input.value.trim()
                        }).then(function (updated) {
                            if (ctx.me) { ctx.me.fullName = updated.fullName; ctx.me.phone = updated.phone; }
                            toast('Profile updated successfully.');
                        }).catch(function (err) {
                            profAlert.replaceChildren(alertBanner(err.message));
                        }).then(function () { saveProfBtn.disabled = false; });
                    }
                }, h('h2', { style: 'margin-top:0;' }, 'Personal Details'), profAlert, emailF.wrap, nameF.wrap, phoneF.wrap, saveProfBtn);

                var passAlert = h('div', {});
                var curF = makeInput('pwd-current', 'Current Password', 'password', '', false);
                var newF = makeInput('pwd-new', 'New Password', 'password', '', false);
                var cfmF = makeInput('pwd-confirm', 'Confirm New Password', 'password', '', false);
                var savePassBtn = h('button', { type: 'submit', class: 'btn btn-outline' }, 'Update Password');

                var passForm = h('form', {
                    class: 'cust-card',
                    onsubmit: function (e) {
                        e.preventDefault();
                        passAlert.replaceChildren();
                        savePassBtn.disabled = true;
                        api('PUT', '/auth/password', {
                            currentPassword: curF.input.value,
                            newPassword: newF.input.value,
                            confirmPassword: cfmF.input.value
                        }).then(function () {
                            curF.input.value = ''; newF.input.value = ''; cfmF.input.value = '';
                            toast('Password changed successfully.');
                        }).catch(function (err) {
                            passAlert.replaceChildren(alertBanner(err.message));
                        }).then(function () { savePassBtn.disabled = false; });
                    }
                }, h('h2', { style: 'margin-top:0;' }, 'Change Password'), passAlert, curF.wrap, newF.wrap, cfmF.wrap, savePassBtn);

                container.replaceChildren(
                    h('div', { class: 'cust-page-head' }, h('h1', { tabindex: '-1' }, 'My Account & Profile')),
                    h('div', { style: 'display:grid;gap:24px;grid-template-columns:repeat(auto-fit,minmax(min(100%,300px),1fr));align-items:start;' },
                        profileForm, passForm)
                );
            })
            .catch(function (err) {
                container.replaceChildren(
                    h('div', { class: 'cust-page-head' }, h('h1', { tabindex: '-1' }, 'My Account & Profile')),
                    UI.errorState(err.message, function () { renderProfile(container, ctx); })
                );
            });
    }

    window.CustomerViews = window.CustomerViews || {};
    window.CustomerViews.renderProfile = renderProfile;
})(window);
