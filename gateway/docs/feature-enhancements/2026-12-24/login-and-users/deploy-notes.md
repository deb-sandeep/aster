# Login, users and home network access: deployment notes

> Format: see [Feature enhancements README](../../README.md)

`<server>` is the server's name on the home network.

## Order

1. `core/scripts/aster-deploy gateway`. It takes a backup first, and copies it to the development machine.
2. On the server, `bin/aster-create-admin <login name>`. It prints a one-time password.
3. Log in through `core/scripts/aster-tunnel`, with Chrome or Firefox. Safari refuses the cookie there, since `localhost` has no HTTPS.
4. Change Caddy as in the [feature design](feature-design.md#home-network-access), after trying the new file on other ports.
5. Trust the certificate on each device, as below.

## Trusting the certificate

Each device does this once. The certificate says that Aster's address really is the server.

On the server, show the fingerprint, to compare with what the device shows:

```
openssl x509 -noout -fingerprint -sha256 -in <Caddy's data folder>/caddy/pki/authorities/local/root.crt
```

Then open `http://<server>/aster-ca.crt` on the device, or copy the file there.

| Device | Steps |
|---|---|
| Mac | Run the command below, then restart the browser |
| iPhone | Open the address in **Safari** and allow the download. **Settings > General > VPN & Device Management**: install the profile. Then **Settings > General > About > Certificate Trust Settings**: switch it on. Without this last step, warnings remain |
| Android | Download the file. **Settings**, search for "CA certificate", choose **Install anyway**, and pick the file. The menu's place depends on the phone. Android then says that the network may be monitored, which is its usual message for any own certificate |
| Linux (Debian, Raspberry Pi OS) | `sudo cp aster-ca.crt /usr/local/share/ca-certificates/ && sudo update-ca-certificates`. For programs such as `curl`. Java and Firefox keep lists of their own |

On a Mac, this adds the certificate to the login keychain and trusts it for web sites only. macOS asks for the user's password:

```
security add-trusted-cert -r trustRoot -p ssl -k ~/Library/Keychains/login.keychain-db ~/Downloads/aster-ca.crt
```

Opening the file instead can fail with error -25294, if Keychain Access picks a keychain that can't hold it.

Firefox on a Mac uses the system's list. On Linux, import the file under **Settings > Privacy & Security > View Certificates > Authorities**.

## Going back

- **Caddy:** copy the saved file back and restart Caddy.
- **Gateway:** `core/scripts/aster-rollback gateway`. Release 1.0.0 ignores the new tables, and everybody is a guest again.

## Restoring a backup

```
gunzip -c backups/nightly/<date>/gateway.sql.gz | mariadb <empty schema>
```
