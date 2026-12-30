#include "../browser/desktop/network_status.h"
#include <cassert>
#include <iostream>

int main() {
  using reddy::LinkEvidence;
  assert(NetworkLabel(LinkEvidence::Unknown) == "Network status unavailable");
  assert(NetworkLabel(LinkEvidence::NoLink).find("No active") == 0);
  assert(NetworkLabel(LinkEvidence::Active).find("unknown") != std::string::npos);
  assert(NetworkLabel(LinkEvidence::Tunnel).find("unverified") != std::string::npos);
  std::cout << "Local snapshot: " << NetworkLabel(reddy::ReadLinks()) << std::endl;
}
