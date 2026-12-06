#!/usr/bin/env sh
# X O - start one client. Example: ./scripts/start-client.sh --host 192.168.1.10 --name Alice
cd "$(dirname "$0")/.."
[ -f target/xo.jar ] || sh scripts/build.sh || exit 1
exec java -cp target/xo.jar xo.client.XOClient "$@"
