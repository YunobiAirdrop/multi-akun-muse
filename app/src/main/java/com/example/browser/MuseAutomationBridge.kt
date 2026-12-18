package com.example.browser

import org.json.JSONObject

enum class MuseDomStage {
    LOADING,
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
    val snippet: String = ""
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
        "Carter", "Brooks", "Bennett", "Parker", "Foster", "Hayes", "Cooper", "reed",
        "Morgan", "Sullivan", "Collins", "Bailey", "Rivera", "Mitchell", "Turner", "ward"
    )

    fun randomUsPersona(): UsPersonaSample {
        val first = FIRST_NAMES.random()
        val lastRaw = LAST_NAMES.random()
        val last = lastRaw.replaceFirstChar { it.uppercase() }
        val day = (10..27).random().toString().padStart(2, '0')
        val month = (1..12).random().toString().padStart(2, '0')
        val year = (1989..2001).random().toString()
        return UsPersonaSample(first, last, "$day-$month-$year")
    }

    private fun jsQuote(raw: String): String = JSONObject.quote(raw)

    /**
     * Inspects the active WebView DOM to determine where the user is in the Muse AI / Meta
     * Email + OTP -> Profile -> VM Provisioning -> Chat flow, and extracts VM ID / usage if shown.
     * Detects Cloudflare / reCAPTCHA / Arkose challenges honestly so user can handle them directly.
     */
    fun buildInspectDomStateScript(): String = """
        (function() {
            try {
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

                var hasChatComposer = !!document.querySelector(
                    'textarea[placeholder*="Message" i], textarea[placeholder*="Ask" i], textarea[placeholder*="Type" i], div[contenteditable="true"][role="textbox"]'
                );

                var hasOtpInput = !!document.querySelector(
                    'input[autocomplete="one-time-code"], input[name*="otp" i], input[name*="code" i], input[placeholder*="code" i], input[placeholder*="123456" i], input[maxlength="6"]'
                ) || document.querySelectorAll('input[maxlength="1"]').length >= 4;

                var hasProfileInputs = !!document.querySelector(
                    'input[name*="first" i], input[placeholder*="first name" i], input[name*="birth" i], input[type="date"], input[placeholder*="DD-MM" i]'
                ) || (lower.indexOf('first name') !== -1 && lower.indexOf('last name') !== -1);

                var hasEmailInput = !!document.querySelector(
                    'input[type="email"], input[name*="email" i], input[placeholder*="email" i]'
                );

                var isPreparingVm = (lower.indexOf('preparing vm') !== -1) ||
                    (lower.indexOf('creating your vm') !== -1) ||
                    (lower.indexOf('setting up your computer') !== -1);

                var stage = 'UNKNOWN';
                if (hasCaptcha) stage = 'HUMAN_CHECK_NEEDED';
                else if (hasChatComposer) stage = 'CHAT_READY';
                else if (isPreparingVm) stage = 'PREPARING_VM';
                else if (hasOtpInput) stage = 'OTP_STEP';
                else if (hasProfileInputs) stage = 'PROFILE_STEP';
                else if (hasEmailInput) stage = 'EMAIL_STEP';

                return JSON.stringify({
                    stage: stage,
                    url: url,
                    vmId: vmId,
                    weeklyPercent: pct,
                    snippet: bodyText.slice(0, 180)
                });
            } catch (e) {
                return JSON.stringify({ stage: 'UNKNOWN', url: '', vmId: '', weeklyPercent: -1, snippet: '' });
            }
        })();
    """.trimIndent()

    fun buildFillEmailAndSubmitScript(email: String): String = """
        (function() {
            var targetEmail = ${jsQuote(email.trim())};
            function setNativeValue(el, value) {
                if (!el) return false;
                var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (desc && desc.set) desc.set.call(el, value);
                else el.value = value;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                return true;
            }
            var emailInput = document.querySelector(
                'input[type="email"], input[name*="email" i], input[autocomplete="email"], input[placeholder*="email" i], input[placeholder*="@" i]'
            );
            if (!emailInput) {
                var textInputs = Array.prototype.slice.call(document.querySelectorAll('input[type="text"], input:not([type])'));
                emailInput = textInputs.find(function(i) { return i.offsetParent !== null; });
            }
            if (!emailInput) return 'NO_EMAIL_INPUT';
            emailInput.focus();
            setNativeValue(emailInput, targetEmail);

            setTimeout(function() {
                var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], input[type="submit"]'));
                var submitBtn = btns.find(function(b) {
                    var txt = (b.innerText || b.value || '').toLowerCase();
                    return b.offsetParent !== null && !b.disabled && (
                        txt.indexOf('continue') !== -1 ||
                        txt.indexOf('send') !== -1 ||
                        txt.indexOf('next') !== -1 ||
                        txt.indexOf('sign in') !== -1 ||
                        txt.indexOf('get started') !== -1 ||
                        txt.indexOf('email') !== -1
                    );
                }) || btns.find(function(b) { return b.type === 'submit' && !b.disabled; });
                if (submitBtn) submitBtn.click();
            }, 350);
            return 'EMAIL_FILLED';
        })();
    """.trimIndent()

    fun buildFillOtpAndSubmitScript(otpCode: String): String = """
        (function() {
            var code = ${jsQuote(otpCode.trim())};
            function setNativeValue(el, value) {
                if (!el) return;
                var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                if (desc && desc.set) desc.set.call(el, value);
                else el.value = value;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
            }
            var singleOtp = document.querySelector(
                'input[autocomplete="one-time-code"], input[name*="otp" i], input[name*="code" i], input[placeholder*="code" i], input[placeholder*="123456" i], input[maxlength="6"]'
            );
            var filled = false;
            if (singleOtp && singleOtp.offsetParent !== null) {
                singleOtp.focus();
                setNativeValue(singleOtp, code);
                filled = true;
            } else {
                var boxes = Array.prototype.slice.call(document.querySelectorAll('input[maxlength="1"], input[inputmode="numeric"]'));
                if (boxes.length >= 4) {
                    boxes.forEach(function(box, idx) {
                        if (idx < code.length) {
                            box.focus();
                            setNativeValue(box, code.charAt(idx));
                        }
                    });
                    filled = true;
                }
            }
            if (!filled) return 'NO_OTP_INPUT';

            setTimeout(function() {
                var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], input[type="submit"]'));
                var verifyBtn = btns.find(function(b) {
                    var txt = (b.innerText || b.value || '').toLowerCase();
                    return b.offsetParent !== null && !b.disabled && (
                        txt.indexOf('verify') !== -1 ||
                        txt.indexOf('continue') !== -1 ||
                        txt.indexOf('submit') !== -1 ||
                        txt.indexOf('confirm') !== -1 ||
                        txt.indexOf('next') !== -1
                    );
                }) || btns.find(function(b) { return b.type === 'submit' && !b.disabled; });
                if (verifyBtn) verifyBtn.click();
            }, 350);
            return 'OTP_FILLED';
        })();
    """.trimIndent()

    fun buildFillProfileAndSubmitScript(
        firstName: String,
        lastName: String,
        dobDdMmYyyy: String,
        passwordOptional: String
    ): String {
        val parts = dobDdMmYyyy.split("-")
        val isoDob = if (parts.size == 3 && parts[2].length == 4) {
            "${parts[2]}-${parts[1]}-${parts[0]}"
        } else {
            dobDdMmYyyy
        }
        return """
            (function() {
                function setNativeValue(el, value) {
                    if (!el || !value) return false;
                    var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                    if (desc && desc.set) desc.set.call(el, value);
                    else el.value = value;
                    el.dispatchEvent(new Event('input', { bubbles: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true }));
                    return true;
                }
                var firstInput = document.querySelector('input[name*="first" i], input[autocomplete="given-name"], input[placeholder*="first" i]');
                var lastInput = document.querySelector('input[name*="last" i], input[autocomplete="family-name"], input[placeholder*="last" i]');
                var dobInput = document.querySelector('input[type="date"], input[name*="birth" i], input[name*="dob" i], input[placeholder*="date" i], input[placeholder*="DD" i], input[placeholder*="MM" i]');
                var passInput = document.querySelector('input[type="password"]');

                var count = 0;
                if (setNativeValue(firstInput, ${jsQuote(firstName)})) count++;
                if (setNativeValue(lastInput, ${jsQuote(lastName)})) count++;
                if (dobInput) {
                    var dobVal = (dobInput.type === 'date') ? ${jsQuote(isoDob)} : ${jsQuote(dobDdMmYyyy)};
                    if (setNativeValue(dobInput, dobVal)) count++;
                }
                if (passInput && ${jsQuote(passwordOptional)}) {
                    if (setNativeValue(passInput, ${jsQuote(passwordOptional)})) count++;
                }

                setTimeout(function() {
                    var btns = Array.prototype.slice.call(document.querySelectorAll('button, [role="button"], input[type="submit"]'));
                    var saveBtn = btns.find(function(b) {
                        var txt = (b.innerText || b.value || '').toLowerCase();
                        return b.offsetParent !== null && !b.disabled && (
                            txt.indexOf('continue') !== -1 ||
                            txt.indexOf('complete') !== -1 ||
                            txt.indexOf('save') !== -1 ||
                            txt.indexOf('next') !== -1 ||
                            txt.indexOf('create') !== -1 ||
                            txt.indexOf('finish') !== -1
                        );
                    }) || btns.find(function(b) { return b.type === 'submit' && !b.disabled; });
                    if (saveBtn) saveBtn.click();
                }, 400);
                return 'PROFILE_FILLED_' + count;
            })();
        """.trimIndent()
    }

    fun buildClickContinueVmScript(): String = """
        (function() {
            var btns = Array.prototype.slice.call(document.querySelectorAll('button, a[role="button"], [role="button"]'));
            var target = btns.find(function(b) {
                var txt = (b.innerText || '').toLowerCase();
                return b.offsetParent !== null && !b.disabled && (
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
        val dobParts = dobDdMmYyyy.split("-")
        val isoDob = if (dobParts.size == 3 && dobParts[2].length == 4) {
            "${dobParts[2]}-${dobParts[1]}-${dobParts[0]}"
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
                    var fEl = document.querySelector('input[name*="first" i], input[autocomplete="given-name"]');
                    if (setNativeValue(fEl, ${jsQuote(first)})) filled++;
                    var fullEl = document.querySelector('input[name="name" i], input[autocomplete="name"]');
                    if (!fEl && setNativeValue(fullEl, ${jsQuote(fullName)})) filled++;
                }
                if (${jsQuote(last)}) {
                    var lEl = document.querySelector('input[name*="last" i], input[autocomplete="family-name"]');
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
        val cleaned = rawJson
            .trim()
            .removeSurrounding("\"")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
        return try {
            val obj = JSONObject(cleaned)
            val stageStr = obj.optString("stage", "UNKNOWN")
            val stage = runCatching { MuseDomStage.valueOf(stageStr) }.getOrDefault(MuseDomStage.UNKNOWN)
            val pct = obj.optInt("weeklyPercent", -1).takeIf { it in 0..100 }
            MuseDomSnapshot(
                stage = stage,
                url = obj.optString("url", ""),
                vmId = obj.optString("vmId", ""),
                weeklyPercent = pct,
                snippet = obj.optString("snippet", "")
            )
        } catch (_: Exception) {
            MuseDomSnapshot(MuseDomStage.UNKNOWN)
        }
    }
}
