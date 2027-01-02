# OnArea

A lightweight SpigotMC plugin that allows you to define specific areas and points within your server. When a player enters a designated area, its name can be automatically displayed on their action bar. The display can also be turned off, so areas can be used purely for server management.

## **Area Creation & Management**

* **Defining Areas:** Create areas by selecting two points (**pos0** and **pos1**) to form a rectangular boundary.
* **IDs & Display Names:** Each area uses an internal ID for management and a customizable display name for players. IDs cannot contain `.` or spaces.
* **Data Persistence:** Area data is saved in `areas.yml` and point data in `points.yml`, so both are preserved after a server restart.

## **Entry & Exit Detection**

* **Real-time Detection:** The plugin checks which area a player is in when they move between blocks (on foot or in a vehicle), teleport, join, or respawn. Movement cancelled by other plugins is ignored.
* **Action Bar Notifications:** The area's display name appears at the bottom-center of the screen (Action Bar) upon entry.
* **Configurable Behavior:** Several action bar behaviors can be customized via the `action-bar` section in `config.yml`.
* **Persistent Display:** When `keep-alive` is set to `true` (default), the action bar message is refreshed continuously while the player remains inside the area.
* **Single Display:** When `keep-alive` is set to `false`, the message is shown only once on entry and fades out naturally after approximately 3 seconds.
* **Automatic Clearing:** When a player exits an area, the action bar stops being sent and fades out on the client side.
* **Instant Clearing:** Setting `force-clear-on-exit` to `true` clears the action bar immediately upon exit instead of waiting for the natural fade.
* **Priority System:** If multiple areas overlap, the one with the fewest blocks takes priority. Areas of the same size are ordered by ID.

## **Hiding Area Names**

Areas used only for management (teleportation, events, the API, or placeholders) don't need to show anything to players.

* **All Areas:** Set `action-bar.enabled` to `false` in `config.yml` (default: `true`).
* **Single Area:** Use `/onarea actionbar <AreaID> off`. The setting is saved in `areas.yml`, and `/onarea list` marks hidden areas.
* **Overlapping Areas:** A hidden area is skipped for display only, so the name of a surrounding visible area is shown instead. Events and placeholders still follow the priority system.

## **Action Bar Compatibility**

The action bar has only one slot, so when other plugins also send messages to it, the messages overwrite each other and the text flickers. If **ProtocolLib** or **PacketEvents** (2.x) is installed, OnArea avoids this by adding the area name to the other plugin's message instead of competing with it.

* **Message Merging:** The other plugin's action bar message is shown together with the area name, with the text set in `merge.separator` placed between them. By default the area name comes after the other message.
* **Optional Dependency:** Only one of ProtocolLib or PacketEvents is needed. If both are installed, only one is used. If neither is installed, the plugin sends the area name on its own.
* **Note:** The action bar is centered on screen, so the other plugin's message shifts slightly when the area name is added.

The following settings are available in the `action-bar` section of `config.yml`:

* `enabled`: Whether to show area names on the action bar at all (default: `true`).
* `mode`: `auto` (default; merges if ProtocolLib or PacketEvents is installed, otherwise sends the area name on its own), `merge` (same as `auto`, but logs a warning to the console if neither is installed), `standalone` (never merges; resends the area name every second).
* `merge.provider`: Which library to use. `auto` (ProtocolLib first), `protocollib`, or `packetevents`.
* `merge.position`: Where to put the area name. `suffix` (after the other plugin's message, default) or `prefix` (before it).
* `merge.separator`: Text placed between the two messages (default: two spaces).

## **Points & Teleportation**

* **Points:** Save your current location and facing direction as a point.
* **Linking:** Link points to an area. The default point is the area's teleport destination.
* **Teleportation:** Teleport to an area or a point. Player names and selectors such as `@p` can be specified.

## **PlaceholderAPI Support**

PlaceholderAPI is optional. When it is installed, area display names can contain placeholders, and the following placeholders are available. If areas overlap, only the prioritized area counts.

* `%onarea_in%`: Whether you are in an area (`yes` / `no`).
* `%onarea_id%`: ID of your current area.
* `%onarea_name%`: Display name of your current area.
* `%onarea_point%`: Name of your current area's default point.
* `%onarea_name_<ID>%`: Display name of the specified area.
* `%onarea_players_<ID>%`: Number of players in the specified area.

## **Multilingual Support**

* Supports 37 languages: 日本語 (`ja`), English (`en`), 简体中文 (`zh`), 한국어 (`ko`), Español (`es`), Português (`pt`), Русский (`ru`), Deutsch (`de`), Français (`fr`), 繁體中文 (`zh_tw`), Svenska (`sv`), Dansk (`da`), Norsk (`no`), Suomi (`fi`), Íslenska (`is`), Nederlands (`nl`), Gaeilge (`ga`), Italiano (`it`), Ελληνικά (`el`), Malti (`mt`), Polski (`pl`), Čeština (`cs`), Slovenčina (`sk`), Magyar (`hu`), Română (`ro`), Български (`bg`), Українська (`uk`), Eesti (`et`), Latviešu (`lv`), Lietuvių (`lt`), Hrvatski (`hr`), Slovenščina (`sl`), Српски (`sr`), Türkçe (`tr`), Tiếng Việt (`vi`), ไทย (`th`), Bahasa Indonesia (`id`)
* The system automatically detects the player's Minecraft client language and displays messages in the corresponding language.
* For unsupported languages, the server's default language will be used. You can configure this in `config.yml` under the language setting (setting it to `auto` will automatically detect the language based on the server's OS).
* To set Norwegian as the server language, keep the quotes: `language: "no"`. Without them, YAML reads `no` as `false`.
* Language files are created only for the languages actually used. You can edit them, or add your own `messages_<code>.yml`.
* When the plugin is updated, new messages are added to your language files while your customized messages are kept.
* Users with `onarea.admin` can also manually set their language using the `/onarea lang` command. These individual settings will persist even after a server restart.

## **Commands**

* `/onarea pos0 [x y z]` – Sets the starting point. Uses your current location if coordinates are omitted.
* `/onarea pos1 [x y z]` – Sets the end point. Uses your current location if coordinates are omitted.
* `/onarea create <ID> <DisplayName>` – Registers a new area between the two specified points.
* `/onarea edit <ID> <DisplayName>` – Updates the display name of an existing area.
* `/onarea delete <ID>` – Deletes the specified area.
* `/onarea actionbar <AreaID> <on|off>` – Shows or hides the area's name on the action bar.
* `/onarea list` – Displays a list of all registered areas.
* `/onarea point set <PointID> [DisplayName]` – Saves your current location as a point.
* `/onarea point delete <PointID>` – Deletes a point.
* `/onarea point list` – Displays a list of all points.
* `/onarea point tp <PointID> [player]` – Teleports to a point.
* `/onarea link <AreaID> <PointID> [default]` – Links a point to an area. Add `default` to make it the default point.
* `/onarea unlink <AreaID> <PointID>` – Removes a link.
* `/onarea tp <AreaID> [player]` – Teleports to the area's default point.
* `/onarea lang` – Displays the current language setting, its source (manual/automatic), and the available languages.
* `/onarea lang <code>` – Changes the language (e.g. `ja`, `en`, `zh_tw`; see the list under Multilingual Support, or use a custom one).
* `/onarea lang reset` – Clears the manual language setting and reverts to automatic detection.
* `/onarea debug` – Displays registered areas with borders. Running it again will hide them.
* `/onarea reload` – Reloads `config.yml`, `areas.yml`, `points.yml` and the language files. Nothing changes if one of them cannot be read. Can also be used from the console.

The console and command blocks can use `edit`, `delete`, `actionbar`, `list`, `link`, `unlink`, `tp`, `point list`, `point delete`, and `point tp`. A player must be specified when teleporting.

## **Permissions**

* `onarea.admin` – Allows using all commands (OP by default).
* `onarea.tp` – Allows teleporting yourself with `/onarea tp` (OP by default).

## **Developer API**

* Get `OnAreaAPI` from Bukkit's ServicesManager to manage areas and points, show or hide area names (`setAreaActionBar`), or teleport players.
* Listen for `AreaEnterEvent` and `AreaLeaveEvent` to react when players enter or leave areas.

## **License**

This plugin is licensed under the MIT License.
