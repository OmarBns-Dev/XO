#!/usr/bin/env sh
# X O - start the server. Example: ./scripts/start-server.sh --host 192.168.1.10
cd "$(dirname "$0")/.."
[ -f target/xo.jar ] || sh scripts/build.sh || exit 1
exec java -cp target/xo.jar xo.server.XOServer "$@"
