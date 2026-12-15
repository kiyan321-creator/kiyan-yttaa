package com.kiyan.yttaa;

import android.net.Uri;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

public class AdBlockHelper {

    private static final Set<String> BLOCKED_DOMAINS =
            new HashSet<>(Arrays.asList(
                    "doubleclick.net",
                    "googlesyndication.com",
                    "adservice.google.com",
                    "googleadservices.com",
                    "pagead2.googlesyndication.com",
                    "ads-twitter.com",
                    "facebook.com/tr",
                    "connect.facebook.net",
                    "popads.net",
                    "popcash.net",
                    "propellerads.com",
                    "revcontent.com",
                    "mgid.com",
                    "taboola.com",
                    "outbrain.com",
                    "adsterra.com",
                    "exoclick.com",
                    "juicyads.com",
                    "hilltopads.com",
                    "trafficjunky.com",
                    "histats.com",
                    "scorecardresearch.com"
            ));

    private static final Set<String> AGGRESSIVE_DOMAINS =
            new HashSet<>(Arrays.asList(
                    "adnxs.com",
                    "rubiconproject.com",
                    "pubmatic.com",
                    "openx.net",
                    "criteo.com",
                    "criteo.net",
                    "casalemedia.com",
                    "smartadserver.com",
                    "adform.net",
                    "adsrvr.org",
                    "advertising.com",
                    "adcolony.com",
                    "applovin.com",
                    "unityads.unity3d.com",
                    "vungle.com",
                    "inmobi.com",
                    "chartboost.com",
                    "tapjoy.com",
                    "mobfox.com",
                    "monetag.com",
                    "clickadu.com",
                    "admaven.com",
                    "onclickalgo.com",
                    "onclkds.com",
                    "richpush.co",
                    "evadav.com",
                    "pushground.com",
                    "galaksion.com",
                    "trafficstars.com",
                    "plugrush.com",
                    "ero-advertising.com",
                    "adcash.com",
                    "shorte.st",
                    "adf.ly",
                    "ouo.io",
                    "safelinkconverter.com",
                    "yandex.ru",
                    "mc.yandex.ru",
                    "hotjar.com",
                    "mixpanel.com",
                    "amplitude.com",
                    "cnzz.com",
                    "51.la"
            ));

    public static boolean isAdUrl(String url) {
        if (url == null || url.trim().isEmpty()) {
            return false;
        }

        String lower = url.toLowerCase();

        if (lower.startsWith("data:")
                || lower.startsWith("blob:")
                || lower.startsWith("javascript:")) {
            return false;
        }

        try {
            Uri uri = Uri.parse(lower);
            String host = uri.getHost();

            if (host == null || host.isEmpty()) {
                return false;
            }

            if (BLOCKED_DOMAINS.contains(host)) {
                return true;
            }

            for (String blocked : BLOCKED_DOMAINS) {
                if (host.endsWith("." + blocked)) {
                    return true;
                }
            }

        } catch (Exception ignored) {
        }

        return false;
    }

    public static boolean isAggressiveAdUrl(String url) {
        if (isAdUrl(url)) {
            return true;
        }

        if (url == null || url.trim().isEmpty()) {
            return false;
        }

        String lower = url.toLowerCase();

        if (lower.startsWith("data:")
                || lower.startsWith("blob:")
                || lower.startsWith("javascript:")
                || lower.startsWith("file://")) {
            return false;
        }

        try {
            Uri uri = Uri.parse(lower);
            String host = uri.getHost();
            String path = uri.getPath();

            if (host == null || host.isEmpty()) {
                return false;
            }

            if (host.equals("google.com") || host.endsWith(".google.com")
                    || host.equals("youtube.com") || host.endsWith(".youtube.com")
                    || host.equals("youtu.be")
                    || host.endsWith(".googlevideo.com")
                    || host.endsWith(".gstatic.com")
                    || host.endsWith(".googleapis.com")) {
                return false;
            }

            if (AGGRESSIVE_DOMAINS.contains(host)) {
                return true;
            }

            for (String blocked : AGGRESSIVE_DOMAINS) {
                if (host.endsWith("." + blocked)) {
                    return true;
                }
            }

            if (host.startsWith("ads.") || host.startsWith("ad.") || host.startsWith("pop.")) {
                return true;
            }

            if (path != null) {
                if (path.contains("/popunder")
                        || path.contains("/clickunder")
                        || path.contains("/adserver")
                        || path.contains("/ad_banner")
                        || path.contains("/banner_ads")
                        || path.contains("/adsby")
                        || path.endsWith("/ads.js")
                        || path.endsWith("/pop.js")
                        || path.endsWith("/adblock.js")) {
                    return true;
                }
            }

        } catch (Exception ignored) {
        }

        return false;
    }
}
