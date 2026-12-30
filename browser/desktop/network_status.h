#pragma once
#include <string>

namespace reddy {
enum class LinkEvidence { Unknown, NoLink, Active, Tunnel };
inline std::string NetworkLabel(LinkEvidence evidence) {
  switch (evidence) {
    case LinkEvidence::NoLink: return "No active external interface reported";
    case LinkEvidence::Active: return "Interface up | VPN coverage unknown";
    case LinkEvidence::Tunnel: return "Tunnel interface up | Coverage unverified";
    default: return "Network status unavailable";
  }
}
LinkEvidence ReadLinks();
}  // namespace reddy
