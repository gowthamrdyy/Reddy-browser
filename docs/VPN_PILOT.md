# Android VPN decision · 0.6.0-alpha.5

**30 December 2026 — Defer a hosted pilot.** Proceed with local diagnostics and a disposable emulator consent lab. No host, account, spend, tester invitations, peer credentials or public exit were created. Reddy's browser APK cannot set up a VPN. The separate WireGuard and WARP actions open the respective app or store after confirmation. A VPN flag means Android selected a VPN transport for Reddy. It cannot identify a provider or certify routing, privacy or other apps.

## Capacity and costs

[Oracle Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm) describes 10 TB of monthly outbound data, possible compute capacity shortages and reclamation of idle machines. [Free Tier details](https://www.oracle.com/cloud/free/faq/) distinguish trial credits from recurring allowances. A quota alone does not establish permission for a shared VPN. Verify the current account agreement, acceptable-use terms, region, transfer accounting, public IPv4, storage, monitoring, taxes and a hard spend limit before committing. There is no approved tenancy or measured gateway throughput.

Planning assumption for a 30-day month with 20% margin for overhead and other traffic. Outbound GB = users × Mbps × hours/day × 3600 × 30 × 1.2 / 8000. Compare actual billed egress across the whole account. Device RX and TX totals cannot substitute for provider counters.

| Testers | Average Mbps while active | Hours/day | Monthly GB | Simultaneous Mbps with margin |
|---|---:|---:|---:|---:|
| 10 | 5 | 2 | 1,620 | 60 |
| 25 | 5 | 2 | 4,050 | 150 |
| 25 | 5 | 5 | 10,125 | 150 |

Use 10,000 GB only as a planning ceiling. Require reliable gateway accounting, reserve all existing usage, alert at 70%, freeze enrollment at 85% or missing counters and stop before paid overage. The tested model has a hard stop state at 100%. Real enforcement must happen earlier to cover reporting delays. Start with at most ten invited volunteers. Twenty-five requires a new review of measured capacity, costs and incidents. The current limit is zero.

## Operational gates

- Name an operator, backup, abuse contact and incident lead. Validate network authorization, provider terms and applicable obligations. Review the [CERT-In directions](https://www.cert-in.org.in/PDF/CERT-In_Directions_70B_28.04.2022.pdf) and [scope FAQ](https://www.cert-in.org.in/PDF/FAQs_on_CyberSecurityDirections_May2022.pdf) with qualified counsel before offering internet access in India. Resolve registration, retention and incident handling before promising privacy. A closed lab does not automatically authorize an internet-facing service.
- Explain device versus app scope, DNS handling, possible exposure of destination addresses, timing, traffic volumes, unencrypted content and customer data to the operator. Document retention, access, removal, outage handling and any fallback to direct traffic. Obtain separate informed opt-in and [Android VPN consent](https://developer.android.com/develop/connectivity/vpn). Never displace an existing VPN silently.
- Review and pin a maintained [WireGuard implementation](https://www.wireguard.com/embedding/) for any later real pilot. Verify provenance, notices, updates and device support. Require individual device keys generated locally, protected at rest with Android Keystore-backed storage and excluded from backups and logs. Exchange only public keys through authenticated enrollment. Never share a peer key between devices.
- On abuse or compromise, stop enrollment, isolate the affected peer, revoke its public key at the gateway, verify loss of access and preserve only required evidence. Handle incident notices and assess impact before reopening. On withdrawal disconnect, remove credentials and configuration from the device, revoke the gateway record and communicate retention. On shutdown revoke all peers and verify original network settings. Browsing remains independent.

## Reproduce the lab

Run `bash android/check.sh` to exercise the offline Java model. It covers consent rejection, stale replies, connecting, all 16 handshake/IPv4/IPv6/DNS combinations, interruption, revocation, removal and quotas. Verified is a model state requiring all four inputs, never a production badge.

With JDK 17 and the Android SDK configured as for the browser, run `python3 android/lab/build.py`. Only on a fresh disposable Android 14 emulator without existing VPN permission, install using `adb install -t android/build/Reddy-VPN-lab-test.apk`. Launch Reddy VPN lab. This separate test-only package binds its service while foregrounded. Only its own traffic to 192.0.2.2/32 is routed to a local test interface. It reads no packets, sets no DNS server and connects to no gateway.

1. Record the baseline network state. Decline Android consent and check disconnected. Grant consent separately and confirm the isolated route. Disconnect and check restoration. Repeat with Home and process death. Forget the test app in Android VPN settings, verify consent is required again and uninstall with `adb uninstall org.reddybrowser.vpnlab`.
2. In the regular APK check Shield → VPN and network on offline, captive, Wi-Fi, mobile, wake and approved external VPN transitions. Compare reported default routes and DNS with Android settings. The optional meter counts app UID byte deltas across profiles only while the panel is open. It cannot measure encrypted tunnel bytes.
3. If a real gateway is later approved, independently check egress IPv4, IPv6 and DNS using controlled endpoints on authorized networks. Measure handshake freshness, endpoint health, latency and actual transfer counters. Interrupt the gateway and revoke a peer. Confirm status and network restoration without unintended fallback.

**Evidence boundary.** Local JVM tests and APK compilation do not exercise real Android consent, network restoration, routing or latency. No device or gateway measurements are available.
