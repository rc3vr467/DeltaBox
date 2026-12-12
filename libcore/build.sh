#!/bin/bash

source ./env_java.sh || true
source ../buildScript/init/env_ndk.sh

BUILD=".build"

rm -rf $BUILD/android \
  $BUILD/java \
  $BUILD/javac-output \
  $BUILD/src

if [ -z "$GOPATH" ]; then
  GOPATH=$(go env GOPATH)
fi

export GOBIND=gobind-matsuri

# resolve module graph after the sing-box core update
#
# go.sum was deleted as part of the sing-box 1.15.0-alpha.17 bump: go.mod's direct and
# indirect requires were updated by hand to match sing-box's own go.mod (no Go toolchain was
# available to run `go mod tidy` directly against this change), but go.sum's checksums are
# tied to exact module content and can't be hand-edited the same way - a stale go.sum next to
# a hand-updated go.mod would fail the build outright with checksum mismatches on every
# version that changed. This `go mod tidy` (which already ran unconditionally on every build,
# even before this bump) regenerates go.sum from scratch against the new go.mod on the very
# next build, which is the normal/supported way to do this when network access during
# development isn't available.
go mod tidy -e || true

# with_wireguard removed: DeltaBox now uses WG Tunnel's standalone TunnelBackend engine for
# every WireGuard profile (see app/src/main/java/io/nekohasekai/sagernet/wgtunnel/) and no
# longer routes any WireGuard profile - standalone or chained/multi-outbound - through
# sing-box's own transport/wireguard endpoint (see ProxyEntity.kt/GroupUpdater.kt for where
# that chained/multi-outbound path used to build a sing-box wireguard outbound and now
# refuses to). Dropping this tag excludes transport/wireguard's Go code from this build
# entirely, since sing-box guards that whole package behind this exact build tag - it is
# not just inert, unused code at runtime, it no longer gets compiled in at all. This also
# removes the only reason this project depended on sagernet/wireguard-go's
# amneziawg-sagernet-fork replace directive in go.mod/go.sum (see the comment there, which
# worked around "undefined: device.HeaderCipherKeySize" in transport/wireguard/endpoint.go) -
# that code no longer compiles, so the workaround for its compile error is moot. Bumped
# sing-box's own version string to 1.15.0-alpha.17 (see sing-box-1_15_0-alpha_17.zip),
# replacing the previous 1.15.0-alpha.13.
"$GOPATH"/bin/gomobile-matsuri bind -v -androidapi 21 -trimpath -ldflags='-s -w -checklinkname=0 -X runtime.godebugDefault=multipathtcp=0,tlssha1=1 -X github.com/sagernet/sing-box/constant.Version=1.15.0-alpha.17' -tags='with_gvisor,with_quic,with_utls,with_clash_api,badlinkname,tfogo_checklinkname0' . || exit 1
rm -r libcore-sources.jar

proj=../app/libs
mkdir -p $proj
cp -f libcore.aar $proj
echo ">> install $(realpath $proj)/libcore.aar"
