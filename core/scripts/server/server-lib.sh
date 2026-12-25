# Shared by Aster's scripts on the server. Sourced, not run.
# Installed by aster-deploy: changes made here are overwritten.

ASTER_HOME="$( cd "$( dirname "${BASH_SOURCE[0]}" )/.." && pwd )"
AGENTS="$HOME/Library/LaunchAgents"
DOMAIN="gui/$( id -u )"
HEALTH_WAIT=60

fail() {
    echo "$( basename "$0" ): $*" >&2
    exit 1
}

check_id() {
    [[ "$1" =~ ^[a-z][a-z0-9-]*$ ]] || fail "'$1' is not an application ID"
}

# field <release folder> <name> [default]
field() {
    local file="$1/app.json"
    [ -f "$file" ] || file="$1/release.json"
    plutil -extract "$2" raw -o - "$file" 2>/dev/null || echo "${3:-}"
}

# The defaults are those of the manifest: see app.schema.json
port_of()   { field "$1" server.port ; }
heap_of()   { field "$1" server.maxHeapMb 256 ; }
health_of() { field "$1" server.healthPath /actuator/health ; }

is_loaded() { launchctl print "$DOMAIN/aster.$1" > /dev/null 2>&1 ; }

# Empty if it isn't running
pid_of() {
    { launchctl print "$DOMAIN/aster.$1" 2>/dev/null || true ; } | awk '$1 == "pid" { print $3 ; exit }'
}

is_healthy() {
    [ "$( curl -s -o /dev/null -m 2 -w '%{http_code}' "http://127.0.0.1:$( port_of "$1" )$( health_of "$1" )" )" = 200 ]
}

# dump_schema <id> <file.sql.gz>
dump_schema() {
    local config="$ASTER_HOME/config/$1/application.properties" file="$2" url schema login password
    setting() { sed -n "s/^spring.datasource.$1=//p" "$config" ; }
    url="$( setting url )" ; login="$( setting username )" ; password="$( setting password )"
    schema="$( echo "$url" | sed -E 's|.*/([a-z0-9_]+)(\?.*)?$|\1|' )"
    # Through a pipe, so the password isn't in the process list
    PATH="/opt/homebrew/bin:$PATH" mariadb-dump --defaults-extra-file=<(
            printf '[client]\nuser=%s\npassword=%s\nhost=127.0.0.1\n' "$login" "$password" ) \
        --single-transaction "$schema" | gzip > "$file" || { rm -f "$file" ; return 1 ; }
}

# Writes the launchd agent for a release of an application
write_agent() {
    local id="$1" release="$2" java
    java="$( /usr/libexec/java_home -v 25 )/bin/java" || fail "Java 25 not found"
    mkdir -p "$ASTER_HOME/logs/$id" "$ASTER_HOME/data/$id" "$AGENTS"
    cat > "$AGENTS/aster.$id.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<!-- Written by aster-activate: changes made here are overwritten -->
<plist version="1.0">
<dict>
  <key>Label</key><string>aster.$id</string>
  <key>ProgramArguments</key>
  <array>
    <string>$java</string>
    <string>-Xmx$( heap_of "$release" )m</string>
    <string>-jar</string>
    <string>$ASTER_HOME/apps/$id/current/server/app.jar</string>
    <string>--aster.home=$ASTER_HOME</string>
    <string>--spring.config.additional-location=file:$ASTER_HOME/config/$id/</string>
  </array>
  <key>WorkingDirectory</key><string>$ASTER_HOME/data/$id</string>
  <key>RunAtLoad</key><true/>
  <key>KeepAlive</key><true/>
  <key>ThrottleInterval</key><integer>10</integer>
  <!-- Core gives running requests and jobs 20 seconds. The default is 5. -->
  <key>ExitTimeOut</key><integer>30</integer>
  <key>StandardOutPath</key><string>$ASTER_HOME/logs/$id/launchd.log</string>
  <key>StandardErrorPath</key><string>$ASTER_HOME/logs/$id/launchd.log</string>
</dict>
</plist>
PLIST
}

unload() {
    is_loaded "$1" || return 0
    launchctl bootout "$DOMAIN/aster.$1" 2>/dev/null || true
    # Longer than ExitTimeOut
    for _ in $( seq 90 ); do
        is_loaded "$1" || return 0
        sleep 0.5
    done
    fail "$1 doesn't stop"
}

load() {
    launchctl enable "$DOMAIN/aster.$1"
    # Right after stopping, launchd sometimes needs another moment
    for _ in $( seq 5 ); do
        launchctl bootstrap "$DOMAIN" "$AGENTS/aster.$1.plist" 2>/dev/null && return 0
        is_loaded "$1" && return 0
        sleep 1
    done
    fail "launchd doesn't accept $AGENTS/aster.$1.plist"
}

wait_healthy() {
    local release="$1" end=$(( $( date +%s ) + HEALTH_WAIT ))
    while [ "$( date +%s )" -lt "$end" ]; do
        is_healthy "$release" && return 0
        sleep 1
    done
    return 1
}
