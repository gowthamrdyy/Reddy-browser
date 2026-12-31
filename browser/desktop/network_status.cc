// Read only local interface flags. No endpoint probes, stored addresses or route edits.
#include "network_status.h"
#if defined(_WIN32)
#include <winsock2.h>
// IP Helper exposes the NETIO table APIs only after the socket address types.
#include <ws2tcpip.h>
#include <windows.h>
#include <iphlpapi.h>
#include <netioapi.h>
#pragma comment(lib, "iphlpapi.lib")
#elif defined(__APPLE__)
#include <ifaddrs.h>
#include <net/if.h>
#include <sys/socket.h>
#include <cstring>
#endif

namespace reddy {
LinkEvidence ReadLinks() {
#if defined(_WIN32)
  PMIB_IF_TABLE2 table = nullptr;
  if (GetIfTable2(&table) != NO_ERROR || !table) return LinkEvidence::Unknown;
  auto result = LinkEvidence::NoLink;
  for (ULONG i = 0; i < table->NumEntries; ++i) {
    const auto& row = table->Table[i];
    if (row.OperStatus != IfOperStatusUp || row.Type == IF_TYPE_SOFTWARE_LOOPBACK) continue;
    result = LinkEvidence::Active;
    if (row.Type == IF_TYPE_TUNNEL || row.Type == IF_TYPE_PPP) {
      result = LinkEvidence::Tunnel;
      break;
    }
  }
  FreeMibTable(table);
  return result;
#elif defined(__APPLE__)
  ifaddrs* entries = nullptr;
  if (getifaddrs(&entries) != 0) return LinkEvidence::Unknown;
  auto result = LinkEvidence::NoLink;
  for (auto* entry = entries; entry; entry = entry->ifa_next) {
    if (!entry->ifa_addr || !entry->ifa_name || !(entry->ifa_flags & IFF_UP) ||
        (entry->ifa_flags & IFF_LOOPBACK)) continue;
    const auto family = entry->ifa_addr->sa_family;
    if (family != AF_INET && family != AF_INET6) continue;
    result = LinkEvidence::Active;
    if (std::strncmp(entry->ifa_name, "utun", 4) == 0 ||
        std::strncmp(entry->ifa_name, "ppp", 3) == 0 ||
        std::strncmp(entry->ifa_name, "ipsec", 5) == 0) {
      result = LinkEvidence::Tunnel;
      break;
    }
  }
  freeifaddrs(entries);
  return result;
#else
  return LinkEvidence::Unknown;
#endif
}
}  // namespace reddy
