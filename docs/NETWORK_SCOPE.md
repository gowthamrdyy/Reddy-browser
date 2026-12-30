# Reddy 0.6.0-alpha.6 · Network coverage

**Decision, 30 December 2026.** Keep the [hosted pilot deferred](VPN_PILOT.md). No gateway, paid service, proxy, DNS change, always-on configuration or system route is installed. The Android companion uses an existing user-managed VPN with per-app inclusion. It cannot create a free VPN account or supply a gateway.

## Set up selected sites

1. Install Reddy and Reddy Sites from the same Android build. Both use the same temporary certificate. Other builds may have a different certificate. Back up important browser data before changing installations.
2. Use an authorized VPN profile with an app inclusion list. Include only **Reddy Sites** (org.reddybrowser.sites), leaving the main browser and other apps outside the list. Reconnect the VPN after changing its settings. Verify destination routes and DNS with the operator. Device-wide mode may also affect other apps.
3. In Personal, open **Shield → VPN and network → Selected sites → Add HTTPS address** before visiting the site. This avoids opening the page first in the ordinary browser. The switch on an existing page cannot undo earlier requests. Moving that page returns its original tab to Start and discards unsaved edits.
4. Each entry matches one exact host across HTTPS ports in this window. Subdomains require separate entries. Tap the host to remove it. Closing the browser activity also removes its list. Existing tabs, page resources and queued downloads are not migrated. Work, Study, Private and locked profiles do not send links to the companion.
5. The companion accepts the full address, including query and fragment, from a matching signed Reddy launch. Its cookies and web storage are separate. Use Clear data in Sites to remove cookies and web storage. Avoid sensitive sites in this test build.

## Scope and recovery

| Context | Behavior | On loss |
|---|---|---|
| Selected typed HTTPS addresses and tapped top-level links | Handed to Reddy Sites. Links, redirects and embedded resources within that window stay under its Android UID. Downloads disabled. Regular Reddy extensions, ad filters and PiP are not included there. | Requires Android to report a validated VPN. A changed or missing network closes the page. Retry reopens the original URL and may lose edits. |
| Regular browser and background transfers | Follow OS and provider policy. This is a navigation preference, not network filtering of every reference, service worker, redirect, existing connection or POST. | No app-level fallback policy for ordinary browsing. |
| Games and other apps | Unchanged by Reddy. Only the external VPN controls inclusion. | Follow OS and VPN policy. |
| macOS and Windows | Right-click → Protection samples local interface flags. A tunnel-like interface may belong to another service. Its absence cannot rule out a VPN. | Reopen the menu to refresh. Reddy never modifies connectivity. |

**No kill switch.** A callback can arrive after packets have left. The app cannot guarantee a specific provider, egress, split route, IPv6 or DNS behavior. Duration starts when observed. Companion traffic is aggregate UID byte change since opening, including overhead and concurrent Sites windows. No URLs are included in counters. Endpoint health, latency, jitter and loss remain unknown. No automatic reconnect or server selection. To recover independently, close Sites and use the provider or system VPN settings. Remove app selections before uninstalling. Uninstalling Reddy does not remove an external VPN.

## Platform review

- [Android per-app VPN](https://developer.android.com/develop/connectivity/vpn) works at app scope. Distinct packages permit inclusion of Sites only. No VPN service is added to the browser or companion.
- [Apple Network Extension](https://developer.apple.com/documentation/xcode/configuring-network-extensions) would require appropriate entitlements, signing, authorization and removal support. [Managed per-app routing](https://developer.apple.com/documentation/networkextension/routing-your-vpn-network-traffic) depends on platform policy. No extension or helper is shipped. The local check uses getifaddrs.
- [Windows VPNv2](https://learn.microsoft.com/windows/client-management/mdm/vpnv2-csp) supports managed traffic policies. A future provider would require deployment, authorization and rollback review. No driver or elevated service is installed. [GetIfTable2](https://learn.microsoft.com/windows/win32/api/netioapi/nf-netioapi-getiftable2) reads local link types.

## Validation and open work

JVM tests cover exact hosts, lookalikes, removal, fresh sessions and all 16 combinations of VPN, internet, validation and captive portal flags. The lab model covers consent, interruption and revocation. C++ tests check conservative labels and a local snapshot. These do not establish packet routing.

Pending authorized device trial: compare the same controlled HTTPS origin in regular Reddy, Sites and a separate test app with the provider disconnected, Sites-only and device-wide. Record IPv4 and IPv6 egress and resolver observations separately. Repeat after sleep, network changes, captive login, VPN replacement, withdrawal and uninstall. Check both states of any provider kill switch and independent recovery. For each mode run five trials of 30 identical small requests and a fixed local test video. Compare median response time, successive delay differences, timeout rate and waiting time. Measure packet loss separately with a controlled transport test. Record aggregate values only. No device results or streaming improvements are claimed.
