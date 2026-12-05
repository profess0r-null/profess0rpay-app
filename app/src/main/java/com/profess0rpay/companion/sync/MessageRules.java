package com.profess0rpay.companion.sync;

import java.util.Locale;
import java.util.regex.Pattern;

public final class MessageRules {
    private static final Pattern SECRET = Pattern.compile(
            "(?iu)\\b(?:otp|one[ -]?time\\s+(?:password|code)|verification\\s+code|security\\s+code|pin\\s+code|password)\\b|ওটিপি|পাসওয়ার্ড|পাসওয়ার্ড");
    private static final Pattern OUTGOING = Pattern.compile(
            "(?iu)\\b(?:cash\\s*out|send\\s*money|mobile\\s*recharge|bill\\s*pay(?:ment)?|transferred\\s+from|debited|withdrawal|paid\\s+to|payment\\s+tk|you\\s+have\\s+sent)\\b");
    private static final Pattern INCOMING = Pattern.compile(
            "(?iu)\\b(?:received|credited|deposit|cash\\s*in)\\b");
    private static final Pattern CUSTOMER_REF = Pattern.compile(
            "(?iu)\\b(?:ref|reference|note|remarks?)\\s*[:.-]?\\s*[^.\\r\\n,;]+");
    private static final Pattern REFERENCE = Pattern.compile(
            "(?iu)(?:trx\\s*id|txn\\s*id|tx\\s*id|transaction\\s*(?:id|number)|ট্রানজেকশন|ট্রান্সেকশন)\\s*[:#-]?\\s*[a-z0-9০-৯]+");
    private static final Pattern BANK_CREDIT = Pattern.compile(
            "(?isu)(?:credited|deposit).*?(?:a/c|ac|acct|account|balance)[:#.]?\\s*[0-9*x]+|(?:a/c|ac|acct|account)[:#.]?\\s*[0-9*x]+\\s+(?:has\\s+been\\s+|is\\s+)?(?:credited|deposit)");
    private static final Pattern MONEY = Pattern.compile(
            "(?iu)(?:tk\\.?|bdt|৳|টাকা)\\s*:?\\s*[0-9০-৯]|[0-9০-৯][0-9০-৯,.]*\\s*(?:tk\\.?|bdt|৳|টাকা)|(?:amount|amt)\\s*:\\s*[0-9০-৯]");

    public static boolean accepts(String body) {
        if (body == null || body.trim().isEmpty()) return false;
        boolean hasRefOrBankCredit = REFERENCE.matcher(body).find() || BANK_CREDIT.matcher(body).find();
        if (!hasRefOrBankCredit || !MONEY.matcher(body).find()) return false;
        // Strip customer-controlled reference/note text before checking OTP/password/outgoing keywords
        String sanitized = CUSTOMER_REF.matcher(body).replaceAll(" ");
        if (SECRET.matcher(sanitized).find()) return false;
        if (OUTGOING.matcher(sanitized).find() && !INCOMING.matcher(sanitized).find()) return false;
        return true;
    }

    public static String notificationSender(String packageName) {
        if (packageName == null) return null;
        switch (packageName.toLowerCase(Locale.ROOT)) {
            case "com.bkash.customerapp":
            case "com.bkash.merchantapp":
                return "bKash";
            case "com.konasl.nagad":
            case "com.konasl.nagad.uddokta":
            case "com.konasl.nagad.merchant":
                return "NAGAD";
            case "com.dbbl.mbs.apps.main":
            case "com.dbbl.nexus.pay":
                return "16216";
            case "bd.com.upay.customer":
            case "bd.com.upay.merchant":
                return "Upay";
            case "com.ibbl.cellfin":
                return "IslamiBank";
            case "com.tappware.tap":
            case "bd.com.tap.customer":
                return "Tap";
            case "com.onebank.okwallet":
                return "01847-348685";
            case "com.ibbl.mcash":
                return "16259";
            case "com.pathao.pay":
            case "com.pathao.user":
                return "PathaoPay";
            case "com.ipay.android":
                return "09638-900800";
            case "com.thecitybank.citytouch":
                return "CITY BANK";
            case "com.bracbank.astha":
                return "BRACBANK";
            default:
                return null;
        }
    }

    public static boolean isSmsAppPackage(String packageName) {
        if (packageName == null) return false;
        switch (packageName.toLowerCase(Locale.ROOT)) {
            case "com.google.android.apps.messaging":
            case "com.android.mms":
            case "com.samsung.android.messaging":
            case "com.oneplus.mms":
            case "com.oplus.mms":
            case "com.coloros.mms":
            case "com.vivo.mms":
            case "com.bbk.mms":
            case "com.iqoo.mms":
            case "com.miui.mms":
            case "com.huawei.mms":
            case "com.hihonor.mms":
            case "com.truecaller":
            case "com.microsoft.android.smsorganizer":
            case "com.textra":
            case "com.simplemobiletools.smsmessenger":
            case "org.fossify.messages":
                return true;
            default:
                return false;
        }
    }
}
