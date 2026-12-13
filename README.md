# Snowdrop

<img src="icon.png" alt="Snowdrop" width="48" height="48">

Share your adventures with the **Snowdrop clan chat (CC)** in Old School RuneScape.

Snowdrop sends your own drops and achievements to the clan’s Discord. The bot chooses what appears in **#drops-and-goals**:

- Drops worth **more than 500,000 gp** and collection-log uniques, including repeat uniques.
- New collection-log entries, combat achievements and pets.
- Skill and total-level milestones, plus completed quests.

## Connect

1. In Snowdrop’s Discord, press **Link account** in **#runelite** and enter your RuneScape name. You need a clan rank; Guest and interest roles do not qualify.
2. Open **Snowdrop’s sidebar tab** in RuneLite. The plugin is enabled when installed.
3. Paste your private **code** and **webhook**, press **Save**, and confirm the popup.

Sharing starts automatically after confirmation. To hide the sidebar tab, turn off **Show sidebar tab** in Snowdrop’s plugin settings. Sharing continues while the tab is hidden. Disable the plugin to stop sharing.

Use **Link account** again to add your alts. All your linked characters use the same code and webhook. **My accounts** lets you remove characters, replace lost credentials or disconnect. Keep your code and webhook private.

Keep RuneLite’s **Loot Tracker** enabled for drops. Enable **Collection log — New addition notification** in OSRS settings, and turn off **Combat Achievement Tasks — Repeat completion**. Some pet messages may appear without the pet’s name when the game does not provide it.

The plugin sends every real skill-level increase and every total-level increase, all detected loot (including low-value items), collection-log additions, combat achievements, pets and quest completions. Discord's filters decide which events appear publicly, so the clan can change milestones and drop thresholds without a plugin update. Clan broadcast settings do not restrict detection.

Logging in, switching accounts or hopping worlds does not announce old achievements. Temporary boosts and post-99 virtual levels are not real level-ups. Quest completions are detected during play; already completed quests are not reposted on login.

## What is sent

Only your own RuneScape name, event time and achievement/item details are sent to the configured Discord webhook over HTTPS. Discord receives your IP address. Nothing is sent before you confirm setup. The plugin does not send chat, screenshots, login details, locations or other players’ loot.

The clan bot checks linked names and Discord clan ranks before publishing. Losing your clan rank disconnects your accounts. Admins can revoke links or ban someone from submitting. This is a clan celebration feed, not proof of an achievement.

## Development

Use Java 11 and run `./gradlew test jar` to build or `./gradlew run` to open a development client. Windows users can use `Start-Snowdrop.cmd`.

For Jagex Accounts, see RuneLite’s [development-client login instructions](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts).
