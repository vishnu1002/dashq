# dashq BLE capture

Tools and captured data for the BLE link between the phone and the TVS iQube cluster.
Nothing here talks to the internet.

## Capture live frames from the dashq app

The app logs every received frame with the tag `DashqBle`:

```powershell
adb logcat -s DashqBle:V > .\ble-$(Get-Date -Format yyyyMMdd-HHmmss).log
```

Then use the app (Scan & connect, open a tab, ride) and stop the capture with Ctrl+C.

The same works for TVS Connect's own log, which prints frames as
`BT-BLE : Data received from cluster ==  <hex>`.

## Decode a capture

```powershell
.\decode-frames.ps1 .\ble-20261219-120000.log
```

The script accepts log lines with `RX <hex>`, `Data received from cluster == <hex>`,
or bare 20-byte hex strings, and prints one decoded line per frame.

## Frame format

```
[0]      start byte     0x5A (0x9B also accepted)
[1]      data id
[2..17]  payload
[18]     checksum       255 - (sum(bytes[0..17]) % 256)
[19]     0xFF end byte
```

| Data id | Frame | Fields used by dashq |
| --- | --- | --- |
| `0x10` | Speedometer | speed `[2]`, odometer `[3..5]/10`, mode `[11]`, ignition `[12]` bit 7, trip `[14..16]/10`, trip mode `[18]` |
| `0x13` | Battery | battery `[2]`, range `[3..4]/10` |
| `0x19` | Trip A/B | trip A `[3..4]/10`, trip B `[9..10]/10` |
| `0x6D` | SKU | sku `[2..13]`, part revision `[15..16]` |
| `0x9D` | Cluster version | hex dump |

Offsets are 0-based indexes into the 20-byte frame.

## Notes

- iQube cluster frames are plain; the XOR obfuscation in the TVS app only applies to the
  document/image transfer channel.
- Frames are 20 bytes, so the default BLE MTU (23) is enough.
- Values come straight from the scooter's cluster, so they are independent of the TVS
  server and of any subscription.
