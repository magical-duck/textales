# Android device acceptance

Status: not yet run on a physical phone. Record phone model, Android version, TTS engine/voice, app version, dataset version, date and tester with each run. Never operate the test interface while driving; use a passenger or controlled location replay.

| Test | Expected behavior | Result |
| --- | --- | --- |
| Fresh install | Database imports, Start available, no network required by app | Not run |
| Precise permission denied | Actionable status; no running location tour | Not run |
| Approximate location only | Precise-location explanation; no misleading alerts | Not run |
| Offline English voice missing | Tour stops with install-voice instruction | Not run |
| Voice installed, network disabled | Full narration completes with no network | Not run |
| GPS disabled, then enabled | Clear status, recovers to fresh fixes | Not run |
| Poor/stale fixes | No new automatic narration | Not run |
| Walk toward / away | Approach triggers; receding does not | Not run |
| Highway approach | Lead time is useful; no abrupt late instruction | Not run |
| Parallel road | Document false positives for tuning | Not run |
| Several co-located markers | No overlapping speech; bounded queue and 3-second gap | Not run |
| Leave area during narration | Stale queued items are discarded | Not run |
| Pause / Resume | Speech stops; Resume restarts interrupted marker | Not run |
| Skip / Replay | Skip advances after gap; Replay works intentionally | Not run |
| Screen locked for 10 minutes | GPS and narration continue during active tour | Not run |
| Navigation app foreground | Tour continues; audio focus behaves appropriately | Not run |
| Incoming call | Narration pauses; resumes only on user command | Not run |
| Bluetooth disconnect/reconnect | Audio route handled without stuck playback | Not run |
| Notification Stop | GPS, speech and service stop | Not run |
| App Stop, process kill, reboot | No unexpected tour restart | Not run |
| Cooldown across restart | Successfully heard/skipped markers suppressed for 30 minutes | Not run |
| 60-minute tour | Record battery delta, temperature, peak memory, query latency | Not run |

Release gate: fix failures, attach measured results, and review source-data exclusions. A host test is not a substitute for any item above.
