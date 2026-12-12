// DeltaBox: two upstream files were deleted from this vendored copy of sing-box
// 1.15.0-alpha.17, package systemconfig, both platform-specific (Windows and Darwin
// respectively) and both importing "github.com/sagernet/sing-tun" - which in turn triggered
// `go: finding module for package github.com/sagernet/sing-tun/dnsinfo` during `go mod tidy`.
// sing-box's own go.mod pins sing-tun to commit 95b95fdbf4fc (2026-12-06), and that commit
// (confirmed directly from SagerNet/sing-tun's own repo, as of this writing, including its
// current main branch) has no dnsinfo package at all. That's a genuine inconsistency in this
// sing-box release itself (its go.mod's pinned sing-tun commit doesn't satisfy what its own
// newly-added platform files need), not anything introduced by this project's build. Deleting
// both files is safe for this app, which only ever builds for Android:
//   - source_windows.go: no build tag of its own, but implicitly Windows-only via its
//     filename suffix per Go's build-constraint rules.
//   - source_darwin.go: had `//go:build cgo`, which composes with its filename's implicit
//     darwin constraint by AND (per Go's own build-constraint docs: "the overall constraint
//     is the AND of the individual constraints" - filename suffix and //go:build directive
//     are never OR'd together), so it only ever built for darwin+cgo, never Android.
// Removing both is safe because source_resolv.go right here (`//go:build !windows`) already
// provides this package's full Source/NewSource/Config implementation for every non-Windows
// platform, Android included (its own build tag doesn't exclude darwin, so on an actual macOS
// build the two deleted files' Source/NewSource would in fact have collided with
// source_resolv.go's own - the still-missing `!darwin` on source_resolv.go's own tag is itself
// a latent upstream inconsistency, irrelevant here since this app never builds for darwin).
// Nothing else in this package or its callers (dns/transport/local/local.go, local_shared.go)
// is Windows- or Darwin-specific or references sing-tun, so no other code needs changing
// because of this removal. If a future sing-box bump re-adds either file with a go.mod that
// actually pins a sing-tun commit containing dnsinfo, this removal (and this comment) can be
// dropped.
package systemconfig

import (
	"net/netip"
	"os"
	"slices"
	"strings"
	"sync/atomic"
	"time"

	M "github.com/sagernet/sing/common/metadata"

	mDNS "github.com/miekg/dns"
)

var defaultServers = []M.Socksaddr{
	M.SocksaddrFrom(netip.AddrFrom4([4]byte{127, 0, 0, 1}), 53),
	M.SocksaddrFrom(netip.IPv6Loopback(), 53),
}

type Config struct {
	Servers         []M.Socksaddr
	Search          []string
	Timeout         time.Duration
	Attempts        int
	Rotate          bool
	soffset         uint32
	SingleRequest   bool
	UseTCP          bool
	TrustAD         bool
	SystemdResolved bool
}

func (c *Config) Equal(other *Config) bool {
	return slices.Equal(c.Servers, other.Servers) &&
		slices.Equal(c.Search, other.Search) &&
		c.Timeout == other.Timeout &&
		c.Attempts == other.Attempts &&
		c.Rotate == other.Rotate &&
		c.SingleRequest == other.SingleRequest &&
		c.UseTCP == other.UseTCP &&
		c.TrustAD == other.TrustAD &&
		c.SystemdResolved == other.SystemdResolved
}

func (c *Config) Signature() []string {
	signature := make([]string, 0, len(c.Servers)+len(c.Search))
	for _, server := range c.Servers {
		signature = append(signature, server.String())
	}
	return append(signature, c.Search...)
}

func (c *Config) ServerOffset() uint32 {
	if c.Rotate {
		return atomic.AddUint32(&c.soffset, 1) - 1
	}
	return 0
}

func defaultSearch() []string {
	hostname, err := os.Hostname()
	if err != nil {
		return nil
	}
	_, domain, found := strings.Cut(hostname, ".")
	if !found || domain == "" {
		return nil
	}
	domain = mDNS.Fqdn(domain)
	if mDNS.IsSubDomain("local.", domain) {
		return nil
	}
	return []string{domain}
}
