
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
}
