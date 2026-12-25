# Shared by the scripts that deal with releases. Sourced, not run.

SCRIPTS="$( cd "$( dirname "${BASH_SOURCE[0]}" )/.." && pwd )"
REPO="$( cd "$SCRIPTS/../../.." && pwd )"
AENV="$SCRIPTS/aster-env"
SERVER_TEST_DB="$HOME/.aster/server-test-db.properties"
SERVER_TEST_DB_PORT=13306

fail() {
    echo "$( basename "$0" ): $*" >&2
    exit 1
}

step() {
    echo "== $*"
}

check_id() {
    [[ "$1" =~ ^[a-z][a-z0-9-]*$ ]] || fail "'$1' is not an application ID"
}

# Folder of an application in the repository
source_of() {
    if [ "$1" = gateway ]; then echo gateway ; else echo "apps/$1" ; fi
}

# app.json, or release.json for the gateway, which isn't an application
descriptor_of() {
    if [ "$1" = gateway ]; then echo release.json ; else echo app.json ; fi
}

load_server() {
    local conf="$SCRIPTS/deploy.local.conf"
    [ -f "$conf" ] || fail "Copy core/scripts/local/deploy.example.conf to deploy.local.conf and fill it in"
    . "$conf"
    [ -n "${ASTER_SERVER:-}" ] || fail "ASTER_SERVER is missing in deploy.local.conf"
    [[ "${ASTER_SERVER_HOME:-}" =~ ^/[A-Za-z0-9._/-]+$ ]] ||
        fail "ASTER_SERVER_HOME must be a full path without spaces"
}

on_server() {
    ssh -o BatchMode=yes -o ConnectTimeout=10 "$ASTER_SERVER" "$@"
}

# Opens a tunnel to the server's database for the tests, until the script ends
open_test_db() {
    if [ ! -f "$SERVER_TEST_DB" ]; then
        on_server "test -f '$ASTER_SERVER_HOME/config/test-db.properties'" ||
            fail "Run bin/aster-create-db --test on the server first"
        ( umask 077 ; on_server "cat '$ASTER_SERVER_HOME/config/test-db.properties'" > "$SERVER_TEST_DB" )
    fi
    ssh -N -o BatchMode=yes -o ExitOnForwardFailure=yes \
        -L "127.0.0.1:$SERVER_TEST_DB_PORT:127.0.0.1:3306" "$ASTER_SERVER" &
    TUNNEL=$!
    trap 'kill $TUNNEL 2>/dev/null || true' EXIT
    for _ in $( seq 20 ); do
        nc -z 127.0.0.1 "$SERVER_TEST_DB_PORT" 2>/dev/null && return
        kill -0 "$TUNNEL" 2>/dev/null || fail "Can't open a tunnel to the server's database"
        sleep 0.5
    done
    fail "The server's database doesn't answer"
}
