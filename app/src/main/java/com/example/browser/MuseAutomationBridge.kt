package com.example.browser

import org.json.JSONObject
import org.json.JSONTokener

enum class MuseDomStage {
    LOADING,
    LANDING_CHOICE,
    EMAIL_STEP,
    OTP_STEP,
    PROFILE_STEP,
    PREPARING_VM,
    CHAT_READY,
    HUMAN_CHECK_NEEDED,
    UNKNOWN
}

data class MuseDomSnapshot(
    val stage: MuseDomStage,
    val url: String = "",
    val vmId: String = "",
    val weeklyPercent: Int? = null,
    val errorText: String = "",
    val snippet: String = "",
    val profileFillState: String = ""
)

data class UsPersonaSample(
    val firstName: String,
    val lastName: String,
    val dobDdMmYyyy: String
)

object MuseAutomationBridge {

    private val FIRST_NAMES = listOf(
        "Mason", "Liam", "Noah", "Ethan", "Logan", "Lucas", "Aiden", "Caleb",
        "Chloe", "Aria", "Maya", "Nora", "Harper", "Savannah", "Clara", "Hazel"
    )
    private val LAST_NAMES = listOf(
        "Carter", "Brooks", "Bennett", "Parker", "Foster", "Hayes", "Cooper", "Reed",
        "Morgan", "Sullivan", "Collins", "Bailey", "Rivera", "Mitchell", "Turner", "Ward"
    )

    private val MONTH_NAMES = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    fun randomUsPersona(): UsPersonaSample {
        val first = FIRST_NAMES.random()
        val last = LAST_NAMES.random()
        val day = (10..27).random().toString().padStart(2, '0')
        val month = (1..12).random().toString().padStart(2, '0')
        val year = (1989..2001).random().toString()
        return UsPersonaSample(first, last, "$day-$month-$year")
    }

    private fun jsQuote(raw: String): String = JSONObject.quote(raw)

    /**
     * Inspects the active WebView DOM across all real Muse AI / Meta AI signup screens:
     * - LANDING_CHOICE ("Personalize your Muse", "Create new account", "Use another account")
     * - EMAIL_STEP (visible email input)
     * - PROFILE_STEP ("Finish creating your account", First name / Last name / Month / Day / Year)
     * - OTP_STEP ("Enter your code to sign up", "6-digit code", 6 digit boxes or single code input)
     * - PREPARING_VM ("Preparing VM", "Setting up your computer")
     * - CHAT_READY (chat composer detected)
     * - HUMAN_CHECK_NEEDED (Cloudflare / reCAPTCHA / hCaptcha / Arkose challenge)
     */
    fun buildInspectDomStateScript(): String = """
        (function() {
            try {
                function isVisible(el) {
                    if (!el) return false;
                    var r = el.getBoundingClientRect();
                    if (r.width === 0 || r.height === 0) return false;
                    var s = window.getComputedStyle(el);
                    return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
                }

                var bodyText = (document.body && document.body.innerText) ? document.body.innerText : '';
                var lower = bodyText.toLowerCase();
                var url = window.location.href || '';

                var hasCaptcha = !!document.querySelector(
                    'iframe[src*="recaptcha"], iframe[src*="turnstile"], iframe[src*="hcaptcha"], iframe[src*="arkose"], .cf-turnstile, #cf-challenge-running'
                ) || (lower.indexOf('verify you are human') !== -1) || (lower.indexOf('i am human') !== -1);

                var vmMatch = bodyText.match(/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/i);
                var vmId = vmMatch ? vmMatch[0] : '';

                var pctMatch = bodyText.match(/(?:used|terpakai)\s*(\d{1,3})\s*%/i) || bodyText.match(/(\d{1,3})\s*%\s*(?:weekly|used)/i);
                var pct = pctMatch ? parseInt(pctMatch[1], 10) : -1;

                var inputs = Array.prototype.slice.call(document.querySelectorAll('input')).filter(isVisible);
                var hasChatComposer = !!Array.prototype.slice.call(document.querySelectorAll(
                    'textarea[placeholder*="Message" i], textarea[placeholder*="Ask" i], textarea[placeholder*="Type" i], textarea[placeholder*="Chat" i], div[contenteditable="true"][role="textbox"]'
                )).find(isVisible);

                var hasOtpKeywords = (lower.indexOf('enter your code') !== -1) ||
                    (lower.indexOf('6-digit code') !== -1) ||
                    (lower.indexOf('confirmation code') !== -1) ||
                    (lower.indexOf('verification code') !== -1) ||
                    (lower.indexOf('resend code') !== -1) ||
                    (lower.indexOf('code we sent') !== -1);

                var singleDigitBoxes = inputs.filter(function(el) {
                    var ml = el.getAttribute('maxlength');
                    var im = (el.getAttribute('inputmode') || '').toLowerCase();
                    var type = (el.type || '').toLowerCase();
                    return ml === '1' || im === 'numeric' || type === 'tel';
                });

                var hasOtpInput = hasOtpKeywords ||
                    !!inputs.find(function(el) {
                        var ac = (el.getAttribute('autocomplete') || '').toLowerCase();
                        var nm = (el.name || '').toLowerCase();
                        var ph = (el.placeholder || '').toLowerCase();
                        return ac === 'one-time-code' || nm.indexOf('otp') !== -1 || nm.indexOf('code') !== -1 || ph.indexOf('code') !== -1 || ph.indexOf('123456') !== -1 || el.getAttribute('maxlength') === '6';
                    }) ||
                    singleDigitBoxes.length >= 4;

                var hasProfileKeywords = (lower.indexOf('finish creating your account') !== -1) ||
                    (lower.indexOf('provide my birthday') !== -1) ||
                    (lower.indexOf('first name') !== -1 && lower.indexOf('last name') !== -1) ||
                    (lower.indexOf('date of birth') !== -1);

                var hasProfileInputs = hasProfileKeywords ||
                    !!inputs.find(function(el) {
                        var nm = (el.name || '').toLowerCase();
                        var ph = (el.placeholder || '').toLowerCase();
                        var ac = (el.getAttribute('autocomplete') || '').toLowerCase();
                        return nm.indexOf('first') !== -1 || ph.indexOf('first name') !== -1 || ac === 'given-name' || el.type === 'date';
                    });

                var hasEmailInput = !!inputs.find(function(el) {
                    var type = (el.type || '').toLowerCase();
                    var nm = (el.name || '').toLowerCase();
                    var ph = (el.placeholder || '').toLowerCase();
                    var ac = (el.getAttribute('autocomplete') || '').toLowerCase();
                    var al = (el.getAttribute('aria-label') || '').toLowerCase();
                    return type === 'email' || ac === 'email' || nm.indexOf('email') !== -1 || ph.indexOf('email') !== -1 || ph.indexOf('@') !== -1 || al.indexOf('email') !== -1;
                }) || (!hasOtpInput && !hasProfileInputs && inputs.length === 1 && (lower.indexOf('email') !== -1 || lower.indexOf('gmail') !== -1));

                var hasLandingChoice = !hasEmailInput && !hasOtpInput && !hasProfileInputs && !hasChatComposer && (
                    lower.indexOf('create new account') !== -1 ||
                    lower.indexOf('use another account') !== -1 ||
                    lower.indexOf('personalize your muse') !== -1 ||
                    lower.indexOf('continue with email') !== -1 ||
                    lower.indexOf('sign up') !== -1 ||
                    lower.indexOf('log in') !== -1 ||
                    lower.indexOf('get started') !== -1
                );

                var isPreparingVm = (lower.indexOf('preparing vm') !== -1) ||
                    (lower.indexOf('creating your vm') !== -1) ||
                    (lower.indexOf('setting up your computer') !== -1) ||
                    (lower.indexOf('setting up your muse') !== -1);

                var errorText = '';
                var alerts = Array.prototype.slice.call(document.querySelectorAll('[role="alert"], .error, [aria-live="assertive"], [aria-invalid="true"]'));
                for (var i = 0; i < alerts.length; i++) {
                    if (isVisible(alerts[i])) {
                        var t = (alerts[i].innerText || '').trim();
                        if (t && t.length <= 220) {
                            errorText = t;
                            break;
                        }
                    }
                }
                if (!errorText) {
                    var errPatterns = [
                        'invalid code', 'incorrect code', 'wrong code', 'code has expired',
                        'code expired', 'that code is', 'not valid', 'please try again',
                        'something went wrong', 'already registered', 'already in use',
                        'too many attempts', 'couldn\'t verify', 'must be at least',
                        'enter a valid email'
                    ];
                    var lines = bodyText.split('\n');
                    for (var j = 0; j < lines.length; j++) {
                        var ln = (lines[j] || '').trim();
                        var lnl = ln.toLowerCase();
                        if (ln.length > 4 && ln.length < 180) {
                            for (var k = 0; k < errPatterns.length; k++) {
                                if (lnl.indexOf(errPatterns[k]) !== -1) {
                                    errorText = ln;
                                    break;
                                }
                            }
                        }
                        if (errorText) break;
                    }
                }

                var stage = 'UNKNOWN';
                if (hasCaptcha) stage = 'HUMAN_CHECK_NEEDED';
                else if (hasChatComposer) stage = 'CHAT_READY';
                else if (isPreparingVm) stage = 'PREPARING_VM';
                else if (hasOtpInput) stage = 'OTP_STEP';
                else if (hasProfileInputs) stage = 'PROFILE_STEP';
                else if (hasEmailInput) stage = 'EMAIL_STEP';
                else if (hasLandingChoice) stage = 'LANDING_CHOICE';

                return JSON.stringify({
                    stage: stage,
                    url: url,
                    vmId: vmId,
                    weeklyPercent: pct,
                    errorText: errorText,
                    profileFillState: window.__usvProfileStatus || '',
                    snippet: bodyText.replace(/\s+/g, ' ').trim().slice(0, 180)
                });
            } catch (e) {
                return JSON.stringify({ stage: 'UNKNOWN', url: '', vmId: '', weeklyPercent: -1, errorText: '', profileFillState: '', snippet: '' });
            }
        })();
    """.trimIndent()

    /**
     * Clicks "Create new account" (priority), or "Use another account" / "Continue with email" /
     * "Sign up" / "Get started" on the Muse landing/AYMH screen.
     */
    fun buildClickCreateNewAccountScript(): String = """
        (function() {
            function isVisible(el) {
                if (!el) return false;
                var r = el.getBoundingClientRect();
                if (r.width === 0 || r.height === 0) return false;
                var s = window.getComputedStyle(el);
                return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
            }
            function smartClick(el) {
                try {
                    el.scrollIntoView({ block: 'center', behavior: 'instant' });
                    el.focus && el.focus();
                    ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function(evt) {
                        var ev = evt.indexOf('pointer') === 0
                            ? new PointerEvent(evt, { bubbles: true, cancelable: true, view: window })
                            : new MouseEvent(evt, { bubbles: true, cancelable: true, view: window });
                        el.dispatchEvent(ev);
                    });
                    el.click && el.click();
                    return true;
                } catch (e) {
                    try { el.click(); return true; } catch (e2) { return false; }
                }
            }

            var candidates = Array.prototype.slice.call(
                document.querySelectorAll('button, a, [role="button"], [tabindex="0"], div')
            ).filter(function(el) {
                if (!isVisible(el)) return false;
                var txt = (el.innerText || el.textContent || '').trim();
                return txt.length >= 4 && txt.length <= 45;
            });

            var priorityPhrases = [
                'create new account',
                'continue with email',
                'use email',
                'use another account',
                'sign up',
                'get started',
                'create account'
            ];

            for (var p = 0; p < priorityPhrases.length; p++) {
                var phrase = priorityPhrases[p];
                var matches = candidates.filter(function(el) {
                    var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim().toLowerCase();
                    return txt === phrase || txt.indexOf(phrase) === 0 || (txt.indexOf(phrase) !== -1 && el.children.length <= 3);
                });
                if (matches.length > 0) {
                    // Prefer the deepest/most specific clickable element (button/role=button/a first)
                    matches.sort(function(a, b) {
                        var aClickable = (a.tagName === 'BUTTON' || a.tagName === 'A' || a.getAttribute('role') === 'button') ? 0 : 1;
                        var bClickable = (b.tagName === 'BUTTON' || b.tagName === 'A' || b.getAttribute('role') === 'button') ? 0 : 1;
                        if (aClickable !== bClickable) return aClickable - bClickable;
                        return a.children.length - b.children.length;
                    });
                    var target = matches[0];
                    if (smartClick(target)) {
                        return 'CLICKED:' + phrase;
                    }
                }
            }
            return 'NO_LANDING_BUTTON';
        })();
    """.trimIndent()

    fun buildFillEmailAndSubmitScript(email: String): String = """
        (function() {
            var targetEmail = ${jsQuote(email.trim())};
            function isVisible(el) {
                if (!el) return false;
                var r = el.getBoundingClientRect();
                if (r.width === 0 || r.height === 0) return false;
                var s = window.getComputedStyle(el);
                return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
            }
            function setNativeValue(el, value) {
                if (!el) return false;
                el.focus();
                var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (desc && desc.set) desc.set.call(el, value);
                else el.value = value;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                el.dispatchEvent(new KeyboardEvent('keyup', { bubbles: true, key: 'a' }));
                return true;
            }
            var inputs = Array.prototype.slice.call(document.querySelectorAll('input')).filter(isVisible);
            var emailInput = inputs.find(function(i) {
                var type = (i.type || '').toLowerCase();
                var nm = (i.name || '').toLowerCase();
                var ac = (i.getAttribute('autocomplete') || '').toLowerCase();
                var ph = (i.placeholder || '').toLowerCase();
                var al = (i.getAttribute('aria-label') || '').toLowerCase();
                return type === 'email' || ac === 'email' || nm.indexOf('email') !== -1 || ph.indexOf('email') !== -1 || ph.indexOf('@') !== -1 || al.indexOf('email') !== -1;
            }) || inputs.find(function(i) {
                var type = (i.type || 'text').toLowerCase();
                return type === 'text';
            });

            if (!emailInput) return 'NO_EMAIL_INPUT';
            setNativeValue(emailInput, targetEmail);

            var attempt = 0;
            function tryClick() {
                attempt++;
                var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], input[type="submit"]')).filter(isVisible);
                var submitBtn = btns.find(function(b) {
                    var txt = (b.innerText || b.value || '').trim().toLowerCase();
                    var disabled = b.disabled || b.getAttribute('aria-disabled') === 'true';
                    return !disabled && (
                        txt === 'continue' ||
                        txt === 'next' ||
                        txt === 'confirm' ||
                        txt.indexOf('continue') !== -1 ||
                        txt.indexOf('send') !== -1 ||
                        txt.indexOf('next') !== -1 ||
                        txt.indexOf('confirm') !== -1 ||
                        txt.indexOf('submit') !== -1 ||
                        txt.indexOf('sign in') !== -1 ||
                        txt.indexOf('sign up') !== -1 ||
                        txt.indexOf('get started') !== -1
                    );
                }) || btns.find(function(b) { return b.type === 'submit' && !b.disabled; });
                if (submitBtn) {
                    submitBtn.click();
                } else if (attempt < 5) {
                    setTimeout(tryClick, 300);
                }
            }
            setTimeout(tryClick, 350);
            return 'EMAIL_FILLED';
        })();
    """.trimIndent()

    fun buildFillOtpAndSubmitScript(otpCode: String): String = """
        (function() {
            var code = ${jsQuote(otpCode.trim())};
            function isVisible(el) {
                if (!el) return false;
                var r = el.getBoundingClientRect();
                if (r.width === 0 || r.height === 0) return false;
                var s = window.getComputedStyle(el);
                return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
            }
            function setDigitOrValue(el, value) {
                if (!el) return false;
                el.focus();
                var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                try {
                    el.dispatchEvent(new KeyboardEvent('keydown', { key: value, bubbles: true, cancelable: true }));
                } catch (e) {}
                if (desc && desc.set) desc.set.call(el, value);
                else el.value = value;
                try {
                    el.dispatchEvent(new InputEvent('input', { bubbles: true, cancelable: true, inputType: 'insertText', data: value }));
                } catch (e) {
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                }
                el.dispatchEvent(new Event('change', { bubbles: true }));
                try {
                    el.dispatchEvent(new KeyboardEvent('keyup', { key: value, bubbles: true, cancelable: true }));
                } catch (e) {}
                return true;
            }

            var inputs = Array.prototype.slice.call(document.querySelectorAll('input')).filter(isVisible);
            var singleOtp = inputs.find(function(el) {
                var ac = (el.getAttribute('autocomplete') || '').toLowerCase();
                var nm = (el.name || '').toLowerCase();
                var ph = (el.placeholder || '').toLowerCase();
                return el.getAttribute('maxlength') !== '1' && (
                    ac === 'one-time-code' || nm.indexOf('otp') !== -1 || nm.indexOf('code') !== -1 ||
                    ph.indexOf('code') !== -1 || ph.indexOf('123456') !== -1 || el.getAttribute('maxlength') === '6'
                );
            });

            var filled = false;
            if (singleOtp) {
                setDigitOrValue(singleOtp, code);
                filled = true;
            } else {
                var boxes = inputs.filter(function(el) {
                    var ml = el.getAttribute('maxlength');
                    var im = (el.getAttribute('inputmode') || '').toLowerCase();
                    var type = (el.type || '').toLowerCase();
                    return ml === '1' || im === 'numeric' || type === 'tel' || type === 'number';
                });
                if (boxes.length < 4 && inputs.length >= 4 && inputs.length <= 8) {
                    boxes = inputs;
                }
                if (boxes.length >= 4) {
                    for (var i = 0; i < Math.min(boxes.length, code.length); i++) {
                        setDigitOrValue(boxes[i], code.charAt(i));
                    }
                    // Also fire a synthetic paste on box[0] if values didn't stick (common in Meta React OTP forms)
                    var stuck = 0;
                    for (var j = 0; j < Math.min(boxes.length, code.length); j++) {
                        if (boxes[j].value === code.charAt(j)) stuck++;
                    }
                    if (stuck < Math.min(4, code.length)) {
                        try {
                            var dt = new DataTransfer();
                            dt.setData('text/plain', code);
                            boxes[0].focus();
                            boxes[0].dispatchEvent(new ClipboardEvent('paste', { clipboardData: dt, bubbles: true, cancelable: true }));
                        } catch (e) {}
                    }
                    filled = true;
                }
            }
            if (!filled) return 'NO_OTP_INPUT';

            var attempt = 0;
            function tryConfirm() {
                attempt++;
                var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], input[type="submit"]')).filter(isVisible);
                var verifyBtn = btns.find(function(b) {
                    var txt = (b.innerText || b.value || '').trim().toLowerCase();
                    var disabled = b.disabled || b.getAttribute('aria-disabled') === 'true';
                    return !disabled && (
                        txt === 'confirm' ||
                        txt === 'verify' ||
                        txt === 'continue' ||
                        txt === 'submit' ||
                        txt === 'next' ||
                        txt.indexOf('confirm') !== -1 ||
                        txt.indexOf('verify') !== -1 ||
                        txt.indexOf('continue') !== -1 ||
                        txt.indexOf('submit') !== -1 ||
                        txt.indexOf('next') !== -1
                    );
                }) || btns.find(function(b) { return b.type === 'submit' && !b.disabled; });
                if (verifyBtn) {
                    verifyBtn.click();
                } else if (attempt < 6) {
                    setTimeout(tryConfirm, 250);
                }
            }
            setTimeout(tryConfirm, 400);
            return 'OTP_FILLED';
        })();
    """.trimIndent()

    /**
     * Handles Muse AI's real "Finish creating your account" screen:
     * - First name / Last name inputs
     * - Optional password input
     * - Native <select> OR custom React/ARIA dropdowns for Month / Day / Year
     * - Clicks "Confirm" (and Continue/Next/Create/Finish/Save)
     */
    fun buildFillProfileAndSubmitScript(
        firstName: String,
        lastName: String,
        dobDdMmYyyy: String,
        passwordOptional: String
    ): String {
        val parts = dobDdMmYyyy.split("-", "/", ".").map { it.trim() }
        val dayNum = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(1, 28) ?: 17
        val monthNum = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 12) ?: 8
        val yearNum = parts.getOrNull(2)?.toIntOrNull()?.takeIf { it in 1940..2006 } ?: 1996
        val dayStr = dayNum.toString()
        val dayPadded = dayStr.padStart(2, '0')
        val monthStr = monthNum.toString()
        val monthPadded = monthStr.padStart(2, '0')
        val monthFull = MONTH_NAMES[monthNum - 1]
        val monthShort = monthFull.take(3)
        val yearStr = yearNum.toString()
        val isoDob = "$yearStr-$monthPadded-$dayPadded"

        return """
            (function() {
                window.__usvProfileStatus = 'RUNNING';
                function isVisible(el) {
                    if (!el) return false;
                    var r = el.getBoundingClientRect();
                    if (r.width === 0 || r.height === 0) return false;
                    var s = window.getComputedStyle(el);
                    return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
                }
                function setNativeValue(el, value) {
                    if (!el || !value) return false;
                    el.focus();
                    var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                    if (desc && desc.set) desc.set.call(el, value);
                    else el.value = value;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    el.dispatchEvent(new Event('blur', { bubbles: true }));
                    return true;
                }
                function smartClick(el) {
                    try {
                        el.scrollIntoView({ block: 'center', behavior: 'instant' });
                        ['pointerdown', 'mousedown', 'pointerup', 'mouseup', 'click'].forEach(function(evt) {
                            var ev = evt.indexOf('pointer') === 0
                                ? new PointerEvent(evt, { bubbles: true, cancelable: true, view: window })
                                : new MouseEvent(evt, { bubbles: true, cancelable: true, view: window });
                            el.dispatchEvent(ev);
                        });
                        el.click && el.click();
                        return true;
                    } catch (e) {
                        try { el.click(); return true; } catch (e2) { return false; }
                    }
                }

                var inputs = Array.prototype.slice.call(document.querySelectorAll('input')).filter(isVisible);
                var firstInput = inputs.find(function(el) {
                    var s = ((el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('autocomplete') || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();
                    return s.indexOf('first') !== -1 || s.indexOf('given-name') !== -1;
                });
                var lastInput = inputs.find(function(el) {
                    var s = ((el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('autocomplete') || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();
                    return s.indexOf('last') !== -1 || s.indexOf('family-name') !== -1;
                });
                var textInputs = inputs.filter(function(el) {
                    var t = (el.type || 'text').toLowerCase();
                    return t === 'text' && el.getAttribute('role') !== 'combobox';
                });
                if (!firstInput && textInputs.length >= 2) firstInput = textInputs[0];
                if (!lastInput && textInputs.length >= 2) lastInput = textInputs[1];

                var dobInput = inputs.find(function(el) {
                    var s = ((el.name || '') + ' ' + (el.placeholder || '') + ' ' + (el.getAttribute('aria-label') || '')).toLowerCase();
                    return el.type === 'date' || s.indexOf('birth') !== -1 || s.indexOf('dob') !== -1;
                });
                var passInput = inputs.find(function(el) { return (el.type || '').toLowerCase() === 'password'; });

                var filled = 0;
                if (setNativeValue(firstInput, ${jsQuote(firstName)})) filled++;
                if (setNativeValue(lastInput, ${jsQuote(lastName)})) filled++;
                if (passInput && ${jsQuote(passwordOptional)}) {
                    if (setNativeValue(passInput, ${jsQuote(passwordOptional)})) filled++;
                }
                if (dobInput) {
                    var dv = (dobInput.type === 'date') ? ${jsQuote(isoDob)} : ${jsQuote(dobDdMmYyyy)};
                    if (setNativeValue(dobInput, dv)) filled++;
                }

                // Helper for native <select>
                function tryNativeSelect(sel, candidates) {
                    if (!sel || sel.tagName !== 'SELECT') return false;
                    var opts = Array.prototype.slice.call(sel.options || []);
                    for (var c = 0; c < candidates.length; c++) {
                        var want = String(candidates[c]).toLowerCase();
                        var match = opts.find(function(o) {
                            var val = (o.value || '').trim().toLowerCase();
                            var txt = (o.text || '').trim().toLowerCase();
                            return val === want || txt === want || txt.indexOf(want) === 0;
                        });
                        if (match) {
                            var desc = Object.getOwnPropertyDescriptor(window.HTMLSelectElement.prototype, 'value');
                            if (desc && desc.set) desc.set.call(sel, match.value);
                            else sel.value = match.value;
                            sel.dispatchEvent(new Event('input', { bubbles: true }));
                            sel.dispatchEvent(new Event('change', { bubbles: true }));
                            return true;
                        }
                    }
                    return false;
                }

                // Check native <select> controls first
                var nativeSelects = Array.prototype.slice.call(document.querySelectorAll('select')).filter(isVisible);
                var monthDone = false, dayDone = false, yearDone = false;
                if (nativeSelects.length >= 3) {
                    nativeSelects.forEach(function(sel) {
                        var meta = ((sel.name || '') + ' ' + (sel.id || '') + ' ' + (sel.getAttribute('aria-label') || '')).toLowerCase();
                        var optText = Array.prototype.slice.call(sel.options || []).map(function(o){ return o.text; }).join(' ').toLowerCase();
                        if (!monthDone && (meta.indexOf('month') !== -1 || optText.indexOf('january') !== -1 || optText.indexOf('jan') !== -1)) {
                            monthDone = tryNativeSelect(sel, [${jsQuote(monthFull)}, ${jsQuote(monthShort)}, ${jsQuote(monthStr)}, ${jsQuote(monthPadded)}]);
                        } else if (!yearDone && (meta.indexOf('year') !== -1 || optText.indexOf('1996') !== -1 || optText.indexOf('2000') !== -1)) {
                            yearDone = tryNativeSelect(sel, [${jsQuote(yearStr)}]);
                        } else if (!dayDone && (meta.indexOf('day') !== -1 || sel.options.length >= 28)) {
                            dayDone = tryNativeSelect(sel, [${jsQuote(dayStr)}, ${jsQuote(dayPadded)}]);
                        }
                    });
                }

                function pickCustomDropdown(labelKeywords, valueCandidates, fallbackIndex, onDone) {
                    var triggers = Array.prototype.slice.call(
                        document.querySelectorAll('[role="combobox"], button[aria-haspopup], div[aria-haspopup], button, [role="button"]')
                    ).filter(isVisible);

                    var trigger = triggers.find(function(el) {
                        var labelText = '';
                        var al = (el.getAttribute('aria-label') || '').toLowerCase();
                        var parent = el.parentElement;
                        if (parent) {
                            var lbl = parent.querySelector('label, span, div');
                            if (lbl && lbl !== el) labelText = (lbl.innerText || '').toLowerCase();
                        }
                        var combined = al + ' ' + labelText;
                        return labelKeywords.some(function(k) { return combined.indexOf(k) !== -1; });
                    });

                    if (!trigger) {
                        var combos = triggers.filter(function(el) {
                            return el.getAttribute('role') === 'combobox' || el.hasAttribute('aria-haspopup');
                        });
                        if (combos.length >= 3 && fallbackIndex < combos.length) {
                            trigger = combos[fallbackIndex];
                        }
                    }

                    if (!trigger) {
                        onDone(false);
                        return;
                    }

                    smartClick(trigger);
                    setTimeout(function() {
                        var opts = Array.prototype.slice.call(
                            document.querySelectorAll('[role="option"], [role="menuitem"], [role="listbox"] li, [role="listbox"] div[tabindex], ul li')
                        ).filter(isVisible);
                        var matched = null;
                        for (var c = 0; c < valueCandidates.length; c++) {
                            var want = String(valueCandidates[c]).toLowerCase();
                            matched = opts.find(function(o) {
                                var t = (o.innerText || o.textContent || '').trim().toLowerCase();
                                return t === want || (want.length >= 3 && t.indexOf(want) === 0);
                            });
                            if (matched) break;
                        }
                        if (matched) {
                            smartClick(matched);
                            setTimeout(function() { onDone(true); }, 250);
                        } else {
                            // Close open dropdown safely if no match
                            try { document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true })); } catch (e) {}
                            setTimeout(function() { onDone(false); }, 180);
                        }
                    }, 320);
                }

                function trySubmit() {
                    var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], input[type="submit"]')).filter(isVisible);
                    var saveBtn = btns.find(function(b) {
                        var txt = (b.innerText || b.value || '').trim().toLowerCase();
                        var disabled = b.disabled || b.getAttribute('aria-disabled') === 'true';
                        return !disabled && (
                            txt === 'confirm' ||
                            txt === 'continue' ||
                            txt === 'next' ||
                            txt.indexOf('confirm') !== -1 ||
                            txt.indexOf('continue') !== -1 ||
                            txt.indexOf('complete') !== -1 ||
                            txt.indexOf('save') !== -1 ||
                            txt.indexOf('next') !== -1 ||
                            txt.indexOf('create') !== -1 ||
                            txt.indexOf('finish') !== -1 ||
                            txt.indexOf('sign up') !== -1
                        );
                    }) || btns.find(function(b) { return b.type === 'submit' && !b.disabled; });
                    if (saveBtn) {
                        smartClick(saveBtn);
                        window.__usvProfileStatus = 'SUBMITTED';
                    } else {
                        window.__usvProfileStatus = 'NEED_CONFIRM_MANUAL';
                    }
                }

                if (dobInput || (monthDone && dayDone && yearDone)) {
                    setTimeout(trySubmit, 350);
                    return 'PROFILE_FILLED_' + filled + '_DOB_OK';
                }

                // Sequentially attempt custom Month -> Day -> Year dropdowns
                var steps = [];
                if (!monthDone) steps.push(function(next) {
                    pickCustomDropdown(['month'], [${jsQuote(monthFull)}, ${jsQuote(monthShort)}, ${jsQuote(monthStr)}, ${jsQuote(monthPadded)}], 0, function(ok) { monthDone = ok; next(); });
                });
                if (!dayDone) steps.push(function(next) {
                    pickCustomDropdown(['day'], [${jsQuote(dayStr)}, ${jsQuote(dayPadded)}], 1, function(ok) { dayDone = ok; next(); });
                });
                if (!yearDone) steps.push(function(next) {
                    pickCustomDropdown(['year'], [${jsQuote(yearStr)}], 2, function(ok) { yearDone = ok; next(); });
                });

                function runSteps(idx) {
                    if (idx >= steps.length) {
                        if (monthDone && dayDone && yearDone) {
                            setTimeout(trySubmit, 350);
                        } else {
                            window.__usvProfileStatus = 'NEED_DOB_MANUAL';
                        }
                        return;
                    }
                    steps[idx](function() { runSteps(idx + 1); });
                }
                setTimeout(function() { runSteps(0); }, 250);
                return 'PROFILE_FILLED_' + filled + '_SELECTING_DOB';
            })();
        """.trimIndent()
    }

    fun buildClickContinueVmScript(): String = """
        (function() {
            function isVisible(el) {
                if (!el) return false;
                var r = el.getBoundingClientRect();
                if (r.width === 0 || r.height === 0) return false;
                var s = window.getComputedStyle(el);
                return s.visibility !== 'hidden' && s.display !== 'none' && s.opacity !== '0';
            }
            var btns = Array.prototype.slice.call(document.querySelectorAll('button, a[role="button"], [role="button"]')).filter(isVisible);
            var target = btns.find(function(b) {
                var txt = (b.innerText || '').trim().toLowerCase();
                var disabled = b.disabled || b.getAttribute('aria-disabled') === 'true';
                return !disabled && (
                    txt === 'continue' ||
                    txt.indexOf('continue') !== -1 ||
                    txt.indexOf('get started') !== -1 ||
                    txt.indexOf('start chat') !== -1 ||
                    txt.indexOf('open chat') !== -1 ||
                    txt.indexOf('accept') !== -1
                );
            });
            if (target) {
                target.click();
                return 'CLICKED';
            }
            return 'NONE';
        })();
    """.trimIndent()

    fun buildGeneralAutoFillScript(
        email: String,
        passwordTransient: String,
        otpCode: String,
        fullName: String,
        dobDdMmYyyy: String
    ): String {
        val nameParts = fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val first = nameParts.firstOrNull().orEmpty()
        val last = if (nameParts.size > 1) nameParts.drop(1).joinToString(" ") else ""
        val dobParts = dobDdMmYyyy.split("-", "/", ".")
        val isoDob = if (dobParts.size == 3 && dobParts[2].length == 4) {
            "${dobParts[2]}-${dobParts[1].padStart(2, '0')}-${dobParts[0].padStart(2, '0')}"
        } else {
            dobDdMmYyyy
        }
        return """
            (function() {
                function setNativeValue(el, value) {
                    if (!el || !value || el.offsetParent === null) return false;
                    var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                    if (desc && desc.set) desc.set.call(el, value);
                    else el.value = value;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    return true;
                }
                var filled = 0;
                if (${jsQuote(email)}) {
                    var emailEl = document.querySelector('input[type="email"], input[name*="email" i], input[autocomplete="email"]');
                    if (setNativeValue(emailEl, ${jsQuote(email)})) filled++;
                }
                if (${jsQuote(passwordTransient)}) {
                    var passEls = document.querySelectorAll('input[type="password"]');
                    passEls.forEach(function(p) {
                        if (setNativeValue(p, ${jsQuote(passwordTransient)})) filled++;
                    });
                }
                if (${jsQuote(otpCode)}) {
                    var otpEl = document.querySelector('input[autocomplete="one-time-code"], input[name*="otp" i], input[name*="code" i], input[maxlength="6"]');
                    if (setNativeValue(otpEl, ${jsQuote(otpCode)})) filled++;
                    else {
                        var boxes = document.querySelectorAll('input[maxlength="1"], input[inputmode="numeric"]');
                        if (boxes.length >= 4) {
                            boxes.forEach(function(b, idx) {
                                if (idx < ${jsQuote(otpCode)}.length) {
                                    if (setNativeValue(b, ${jsQuote(otpCode)}.charAt(idx))) filled++;
                                }
                            });
                        }
                    }
                }
                if (${jsQuote(first)}) {
                    var fEl = document.querySelector('input[name*="first" i], input[autocomplete="given-name"], input[placeholder*="first" i]');
                    if (setNativeValue(fEl, ${jsQuote(first)})) filled++;
                    var fullEl = document.querySelector('input[name="name" i], input[autocomplete="name"]');
                    if (!fEl && setNativeValue(fullEl, ${jsQuote(fullName)})) filled++;
                }
                if (${jsQuote(last)}) {
                    var lEl = document.querySelector('input[name*="last" i], input[autocomplete="family-name"], input[placeholder*="last" i]');
                    if (setNativeValue(lEl, ${jsQuote(last)})) filled++;
                }
                if (${jsQuote(dobDdMmYyyy)}) {
                    var dEl = document.querySelector('input[type="date"], input[name*="birth" i], input[name*="dob" i]');
                    if (dEl) {
                        var dv = (dEl.type === 'date') ? ${jsQuote(isoDob)} : ${jsQuote(dobDdMmYyyy)};
                        if (setNativeValue(dEl, dv)) filled++;
                    }
                }
                return 'AUTOFILLED_' + filled;
            })();
        """.trimIndent()
    }

    fun parseDomSnapshot(rawJson: String): MuseDomSnapshot {
        if (rawJson.isBlank() || rawJson == "null") return MuseDomSnapshot(MuseDomStage.UNKNOWN)
        return try {
            val unwrapped = when (val parsed = JSONTokener(rawJson).nextValue()) {
                is JSONObject -> parsed
                is String -> JSONObject(parsed)
                else -> return MuseDomSnapshot(MuseDomStage.UNKNOWN)
            }
            val stageStr = unwrapped.optString("stage", "UNKNOWN")
            val stage = runCatching { MuseDomStage.valueOf(stageStr) }.getOrDefault(MuseDomStage.UNKNOWN)
            val pct = unwrapped.optInt("weeklyPercent", -1).takeIf { it in 0..100 }
            MuseDomSnapshot(
                stage = stage,
                url = unwrapped.optString("url", ""),
                vmId = unwrapped.optString("vmId", ""),
                weeklyPercent = pct,
                errorText = unwrapped.optString("errorText", ""),
                snippet = unwrapped.optString("snippet", ""),
                profileFillState = unwrapped.optString("profileFillState", "")
            )
        } catch (_: Exception) {
            MuseDomSnapshot(MuseDomStage.UNKNOWN)
        }
    }
}
