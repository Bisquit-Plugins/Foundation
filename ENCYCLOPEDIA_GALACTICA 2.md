# Encyclopedia Galactica

## Commands

`<player>` is optional where shown in brackets; without it the command acts on whoever runs it. "Op" means permission level 2

### Travel

| Command | Who | What it does |
|---|---|---|
| `/dimensiontp <body> [player]` | Op | Sends a player to a celestial body (moon, mars, ...) as if they landed there |
| `/gchouston` | Anyone | Returns you to your Overworld spawn when stranded in space. Run twice within ~12 seconds to confirm. Fails in the Overworld and, outside creative, in challenge mode |
| `/gchouston <player>` | Op | Sends that player home right away, no confirmation |

### Space stations

| Command | Who | What it does |
|---|---|---|
| `/ssinvite <player>` | Station owner | Lets a player onto your stations |
| `/ssinvite +all` / `-all` | Station owner | Opens your stations to everyone or closes them again |
| `/ssuninvite <player>` | Station owner | Takes a player off your stations' guest list |
| `/ssnewowner <station> <player>` | Op | Hands station number `<station>` to a new owner |

### Player gear

| Command | Who | What it does |
|---|---|---|
| `/gckit [player]` | Op | Gives an emergency kit |
| `/gcinv save <player>` | Op | Saves the player's gear slots (mask, tanks, parachute, ...) |
| `/gcinv restore <player>` | Op | Puts saved gear back |
| `/gcinv drop <player>` | Op | Drops the player's gear on the ground |
| `/gcinv clear <player>` | Op | Deletes the player's gear |

### Astro miners

| Command | Who | What it does |
|---|---|---|
| `/gcastrominer show [player]` | Op | Shows how many astro miners a player has out |
| `/gcastrominer set <count> [player]` | Op | Sets that count |
| `/gcastrominer reset [player]` | Op | Sets that count to 0 |

### Weather

All act on the dimension you are in, and only where that weather exists

| Command | Who | What it does |
|---|---|---|
| `/toggleduststorm` | Op | Starts or stops a dust storm |
| `/togglefrozenstorm` | Op | Starts or stops a frozen storm |
| `/togglemeteoricrain` | Op | Starts or stops meteoric rain |

### Space race

| Command | Who | What it does |
|---|---|---|
| `/joinspacerace` (alias `/joinrace`) | Anyone | Accepts a pending space race team invitation |

### Development only

| Command | Who | What it does |
|---|---|---|
| `/tour <line>` | Op | Runs one tour script step. Exists only when the game starts with `-Dfoundation.tourCommands=true` |
