# Settai Android UI inventory

Step 1 review for `feature/friend-visits`, based on app build 162 at `eafa637`. The destinations are proposals for the three-tab rebuild.

- **Chats** opens the inbox, with a compact animated stage, status, friends strip, and pinned AI conversation. **Requests** and **Invite** sit in the header. Invite opens link sharing, exact username search, and college discovery.
- **Characters** starts with **+ Create your own**, then **My characters**, **All characters**, and a small **Fun** entry. Custom and built-in characters use the same card layout. Detail pages are the home for size, start, outfits, powers, and care. Custom characters also get **Edit in Studio**.
- **Me** shows the profile and a prominent **Settings** row. The single Settings page groups **Profile & privacy**, **Friends & visits**, **Companion**, **Brain**, **Storage & data**, and **About**. About includes the seven-tap developer switch.
- Use 16dp side spacing, shared typography and accent, light and dark themes, and standard list rows and controls. Use icons for navigation and keep emoji in conversations and character effects. Give each screen one primary button. Use overflow for secondary actions where the table places them there.

**Usage** is estimated from how people reach and use the control. **Often**, **Sometimes**, **Rare**, and **Setup** are review labels. **Confirm** marks a dialog or dismissal control. **Proposed** marks new behavior or a new entry. Dynamic lists use one row for the repeated control and name fixed choices where helpful. Duplicate entry points get their own rows when they can be reached from different screens. **Remove shortcut** means the proposed destination retains the operation. Review acceptance compares all current routes, Android permission and build variants, and the separate Friends and AI histories.

## Review checks

1. Approve where each feature goes before moving navigation. Keep the current Cloudflare service and Android account, permission, history, and character preferences during the rebuild.
2. Build after each screen group. Check light and dark themes, a narrow screen, large text, and accessible labels for icon-only actions. Check launcher entry, invite deep links, notifications, and the floating chat popup.
3. Start three friends on Chats with a test contact available. Allow ten seconds per task. Ask each person to find the character size slider, find **Block** in a friend conversation, and send **Dance** to the test contact.

## Navigation, Chats and discovery

| Screen | Option | What it does | Used often? | Proposed destination |
| --- | --- | --- | --- | --- |
| Launcher | Tap app icon | Opens Characters for first setup and Chats after initial setup | Often | Keep in Chats with first-run entry in Characters |
| Launcher shortcut | Bring back Settai | Opens Home and starts or restores the overlay if permitted | Sometimes | Keep shortcut to Characters → Main character |
| Bottom navigation | Chats | Opens Friends home, chats and pinned AI | Often | Keep Chats |
| Bottom navigation | Characters | Opens companion configuration and gallery | Often | Keep Characters |
| Bottom navigation | Create | Opens Studio and Shows launch cards | Sometimes | Remove tab shortcut → Characters → Studio and Fun |
| Bottom navigation | Explore | Opens searchable feature tiles | Sometimes | Remove tab shortcut after every Explore entry below is relocated |
| Bottom navigation | Settings | Opens the main app settings listing | Sometimes | Move to Me → Settings |
| Top-level navigation | Back | Closes the active detail or settings subpage and returns to the previous destination | Often | Keep system Back and local up navigation in all three tabs |
| Chats stage | In class | Publishes this status to accepted friends | Sometimes | Keep in Chats → stage status picker |
| Chats stage | Exam mode | Publishes the exam status to accepted friends | Sometimes | Keep in Chats → stage status picker |
| Chats stage | Free | Publishes availability to accepted friends | Sometimes | Keep in Chats → stage status picker |
| Chats stage | Sleeping | Publishes the sleeping status | Sometimes | Keep in Chats → stage status picker |
| Chats stage | Eating | Publishes the eating status | Sometimes | Keep in Chats → stage status picker |
| Chats friends strip | Friend avatar and name | Opens their thread and shows their status and mutual-message streak | Often | Keep a compact friends strip in Chats |
| Chats friends strip | Friend options ⋮ | Opens friend-specific safety controls | Sometimes | Keep in Chats and reuse the thread options handler |
| Chats header | Invite a friend | Opens one-time link sharing or invite redemption | Sometimes | Keep as Invite in Chats header |
| Chats header | Settings gear | Opens Friends settings and the full Settings link | Sometimes | Remove shortcut → Me → Settings |
| Chats home | Find friends | Opens exact username search and college suggestions | Sometimes | Move to Chats → Invite → Find friends |
| Chats home | Requests | Opens pending incoming and outgoing friend requests | Sometimes | Move to Chats header |
| Chats inbox | Pinned companion (AI) | Opens the main character's AI conversation | Often | Keep first conversation in Chats |
| Chats inbox | Friend conversation row | Opens the friend history and shows latest text or action, time and unread count | Often | Keep in Chats |
| Chats inbox | Conversation options ⋮ | Offers safety controls on a particular friend | Sometimes | Keep in Chats → same options as friend thread |
| Invite and first contact setup | Display name field | Edits the name stored on the phone and synced to the Friends account | Setup | Keep setup in Chats → Invite and edit in Me → Profile & privacy |
| Invite and first contact setup | Save name | Registers or updates the Friends profile | Setup | Keep as the primary profile setup action |
| Invite | Share invite link | Creates one expiring link and opens Android sharing | Sometimes | Keep in Chats → Invite |
| Invite | Paste an invite link or code | Accepts a received link or invite token | Sometimes | Keep in Chats → Invite |
| Invite | Connect | Redeems the invite and opens the new friend chat | Sometimes | Keep in Chats → Invite |
| Invite handoff | Open in Settai link / copy invite code | Opens the Android invite route from the fallback page or lets a person paste the code | Sometimes | Keep the link handoff into Chats → Invite |
| Find friends | Exact username field | Enters the username to look up | Sometimes | Keep in Chats → Invite → Find friends |
| Find friends | Search | Queries discoverable accounts by exact username | Sometimes | Keep in Chats → Invite → Find friends |
| Find friends results | Send request | Requests a connection from the exact-match result | Sometimes | Keep in Chats → Invite |
| From your college | Send request | Sends a request from the opted-in same-code list | Sometimes | Keep in Chats → Invite → From your college |
| Discovery results | Friend options ⋮ | Opens Block or Report for a search or college result | Sometimes | Keep in Chats → Invite |
| Find friends | Discovery settings | Opens username, discoverability and college-code settings | Setup | Link to Me → Settings → Profile & privacy |
| Requests | Accept | Creates a Friends connection | Sometimes | Keep in Chats → Requests |
| Requests | Decline | Clears an incoming request and invokes the existing retry delay | Sometimes | Keep in Chats → Requests |
| Requests | Refresh requests | Fetches pending requests again | Sometimes | Keep as refresh in Chats → Requests |
| Requests | Request options ⋮ | Opens Block and Report for the sender or recipient | Sometimes | Keep in Chats → Requests |
| Friend thread | Message field | Composes a text message to that friend | Often | Keep in Chats → conversation |
| Friend thread | Send | Sends the composed message and starts a visit where supported | Often | Keep as primary composer action in Chats |
| Friend thread | Heart | Sends a quick heart message | Often | Keep in Chats → conversation quick actions |
| Friend thread | Nudge | Sends a quick animated nudge | Sometimes | Keep in Chats → conversation quick actions and display one entry in the action picker |
| Friend thread | Reached safely | Sends a preset safety check-in | Sometimes | Keep in Chats → conversation quick actions |
| Friend action strip | Dance | Sends the visitor dance animation | Sometimes | Keep easy to find in Chats → conversation actions |
| Friend action strip | Screen crack | Sends a drawn crack effect | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Hug | Sends a hug animation | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Kiss | Sends a kiss animation | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Party | Sends a party animation | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Splash | Sends the character's splash animation | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Superpower | Sends a character power animation | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Sleep | Sends a sleep animation | Sometimes | Keep in Chats → conversation actions |
| Friend action strip | Nudge | Second entry for the same nudge | Sometimes | Remove duplicate shortcut → keep Nudge in quick actions |
| Friend thread | Replay | Replays a received action locally | Sometimes | Keep on each action message in Chats |
| Friend thread | Friend options ⋮ | Opens Block and Report, and currently links to chat settings | Sometimes | Keep in Chats → conversation header |
| Friend options | Block | Opens confirmation to stop both directions of contact | Rare | Keep in Chats → friend options |
| Friend options | Block confirmation | Confirms the selected account and closes the local thread entry | Confirm | Keep in Chats → friend options |
| Friend options | Report | Opens account report reasons | Rare | Keep in Chats → friend options |
| Friend options | Harassment | Selects this account report reason | Rare | Keep in Chats → Report |
| Friend options | Spam | Selects this account report reason | Rare | Keep in Chats → Report |
| Friend options | Other | Selects this account report reason | Rare | Keep in Chats → Report |
| Friend options | Send report | Submits the chosen reason to the Friends service | Rare | Keep in Chats → Report |
| Friend options | Cancel | Exits the current block or report confirmation | Confirm | Keep in Chats → friend options |
| Thread chat settings | Disconnect | Removes the connection after confirmation | Rare | Move to Chats → friend options with the existing confirmation |
| Thread chat settings | Confirm / Cancel disconnect | Completes or dismisses unlinking | Confirm | Keep in Chats → friend options |
| Friends settings | Set or edit display name | Saves the locally displayed profile name | Setup | Move to Me → Settings → Profile & privacy |
| Friends settings | Floating friend visits | Enables friend animation over the screen | Sometimes | Move to Me → Settings → Friends & visits |
| Friends settings | Allow Usage Access to detect games | Opens Android access settings for optional game detection | Setup | Link from Me → Settings → Friends & visits to Profile & privacy permissions |
| Friends settings | Message notifications | Requests permission or opens Android app notifications | Setup | Move to Me → Settings → Friends & visits |
| Friends settings | Username and who can find me | Opens discovery settings | Setup | Move to Me → Settings → Profile & privacy |
| Friends settings | Blocked accounts | Opens the block list | Rare | Move to Me → Settings → Profile & privacy |
| Friends settings | Who can send actions | Selects everyone, chosen friends, or off | Sometimes | Move to Me → Settings → Friends & visits |
| Friends settings | Choose friends | Selects which accepted friends may send actions | Sometimes | Move to Me → Settings → Friends & visits |
| Friends settings | Save action settings | Writes the selected receiver policy | Sometimes | Keep in Me → Settings → Friends & visits |
| Friends settings | All Settai settings | Switches into the app-wide Settings screen | Sometimes | Remove shortcut → Me → Settings |
| Discovery settings | Username | Edits the unique search username | Setup | Move to Me → Settings → Profile & privacy |
| Discovery settings | Everyone | Opts into discoverability | Setup | Move to Me → Settings → Profile & privacy |
| Discovery settings | Only by invite link | Sets invite-only discoverability | Setup | Move to Me → Settings → Profile & privacy |
| Discovery settings | College code | Enters a private code for same-college discovery | Setup | Move to Me → Settings → Profile & privacy |
| Discovery settings | Remove college code | Marks the currently saved code for removal | Rare | Move to Me → Settings → Profile & privacy |
| Discovery settings | Save discovery settings | Applies username, visibility and code changes | Setup | Keep in Me → Settings → Profile & privacy |
| Discovery settings | Load discovery settings | Retries loading settings after an error | Sometimes | Keep inline retry in Me → Settings → Profile & privacy |
| Blocked accounts | Unblock | Removes the block and allows a new request or invite | Rare | Keep in Me → Settings → Profile & privacy |
| Blocked accounts | Options ⋮ | Allows reporting the displayed blocked account | Rare | Keep in Me → Settings → Profile & privacy |
| Friends deep link and notification screen | Back, chat, invite and settings controls | Opens the same friend UI for notifications and links | Sometimes | Keep in Chats and share the controls inventoried above |
| Sample visits route | Maya, Ravi, Previous, Next, tap and hold visitor | Lets a sample intent show and step through demo visits | Rare | Hide under Me → Settings → About → Help if the sample route is retained |

## Characters, Studio and Explore

| Screen | Option | What it does | Used often? | Proposed destination |
| --- | --- | --- | --- | --- |
| Characters overview | Companion count | Chooses Solo, Duo or Trio on the screen | Sometimes | Move under Characters → Manage companions so the gallery starts with Studio |
| Characters overview | Partner 1 | Opens the first partner picker | Sometimes | Characters → Manage companions |
| Characters overview | Partner 2 | Opens the second partner picker in Trio | Sometimes | Characters → Manage companions |
| Partner picker | Auto | Lets Settai choose the partner | Sometimes | Characters → Manage companions |
| Partner picker | Saved character row | Chooses or changes the selected partner | Sometimes | Characters → Manage companions |
| Partner picker | Cancel | Dismisses the partner picker | Confirm | Keep in Characters → Manage companions |
| Character gallery | Built-in character card | Opens the companion's details, with a check on the main character | Often | Characters → All characters |
| Character gallery | Custom character card | Opens a saved Studio character with the same main/size/start controls | Often | Characters → My characters, same card layout as All characters |
| Character gallery | Wardrobe | Opens outfits for the current companion | Sometimes | Remove shortcut → Characters → selected detail → Outfits |
| Character gallery | Make your own | Opens the separate Create tab | Sometimes | Replace with first card + Create your own → Studio |
| Create tab | Character Studio | Opens the photo and custom character editor | Sometimes | Move to Characters → + Create your own |
| Create tab | Shows | Opens the show library and editor | Sometimes | Move to Characters → Fun → Shows |
| Character details | All characters / Back | Returns to the gallery | Often | Keep in Characters |
| Character details | Main tab | Shows main role, size, start and care | Often | Keep these controls directly in character details |
| Character details | Make my main character | Sets the selected character as main | Sometimes | Keep in Characters → details |
| Character details | Companion size | Sets the character's floating size | Sometimes | Keep as a directly visible slider in Characters → details |
| Character details | Start companion | Starts the overlay for the main companion | Often | Keep as primary action in Characters → main character details |
| Character details | Stop companion | Stops the running overlay | Often | Keep in Characters → running character details |
| Character details | Allow overlay prompt | Requests Android's display over other apps permission when starting requires it | Setup | Keep at Start; link to Me → Profile & privacy → permissions |
| Character details | Care tools | Opens care reminders | Sometimes | Keep in Characters → details → Care |
| Character details | Behaviour tab | Shows character-specific persona controls | Sometimes | Keep in Characters → details → Behaviour |
| Character details | View character memories | Opens that character's Diary tab | Sometimes | Keep in Characters → details → Diary |
| Character details | Brain & AI tab | Explains the shared provider and model configuration | Setup | Replace the tab with a link in details ⋮ to Me → Settings → Brain |
| Character details | Open shared Brain & AI settings | Opens the shared Brain configuration | Setup | Route to Me → Settings → Brain |
| Character details | Diary tab and timeline | Shows the selected character's local memories | Sometimes | Keep in Characters → details → Diary |
| Character details | Add memory / rule in full diary | Opens the selected character's editable diary | Sometimes | Keep in Characters → Diary |
| Character details | Appearance tab / Open wardrobe | Shows outfit controls for the selected character | Sometimes | Make Outfits a direct detail section |
| Character details | Edit in Creator Studio | Opens the current custom character's Studio draft | Sometimes | Rename Edit in Studio and keep in custom details |
| Character details | Skills tab / Open skills | Opens supported errands, senses and permissions | Sometimes | Characters → details → Powers & skills |
| Character details | Shared power settings | Opens shared automatic-powers settings | Setup | Link to Me → Settings → Companion → powers |
| Character behaviour | Playfulness, chattiness, curiosity, energy, boldness and drama | Edits the supported per-character traits | Sometimes | Keep in Characters → details → Behaviour |
| Character behaviour | Restore character defaults / Restore / Cancel | Confirms resetting the selected character's traits | Rare | Keep in Characters → Behaviour overflow |
| Character memory | Maximum entries and Keep for | Updates local per-character diary limits with confirmation when entries can be lost | Rare | Keep in Characters → Diary → Settings, also link from Me → Storage & data |
| Character memory | Confirm / Cancel trimming | Applies or dismisses a pending lower history limit | Confirm | Keep confirmation with the character's diary controls |
| Character diary timeline | Refresh | Reloads visible entries | Sometimes | Keep in Characters → Diary |
| Character diary timeline | Pin / Unpin | Controls which memories remain pinned | Sometimes | Keep in Characters → Diary → entry options |
| Character diary timeline | Delete / Cancel | Removes or retains a local entry after confirmation | Rare | Keep in Characters → Diary → entry options |
| Wardrobe | Animated preview | Previews outfits during character animations | Sometimes | Keep in Characters → details → Outfits |
| Wardrobe | All on | Enables all supported accessories | Sometimes | Keep in Outfits |
| Wardrobe | Minimal | Turns all optional items off | Sometimes | Keep in Outfits |
| Wardrobe | Defaults | Restores default wear | Rare | Keep in Outfits overflow |
| Wardrobe | Each character's item switch | Enables the corresponding outfit or accessory | Sometimes | Keep as one switch per supported item in Outfits |
| Wardrobe | Style selector | Picks variations such as a Top hat, Party hat or Lungi turban where offered | Sometimes | Keep next to the associated item |
| Studio | Back | Returns to the previous Characters screen | Often | Keep in Characters → Studio |
| Studio | Undo | Restores the previous draft change | Sometimes | Keep in Studio header |
| Studio | Discard all changes | Restores the draft to its state on entry after confirmation | Rare | Keep in Studio ⋮ |
| Studio discard dialog | Discard / Keep editing | Applies or dismisses the reset | Confirm | Keep in Studio |
| Studio | Export character | Opens Android sharing for the character definition | Rare | Keep in Studio ⋮ |
| Studio | Import character | Opens import from a sharing file or pasted definition | Rare | Keep in Studio ⋮ |
| Studio import | Definition text / Import | Pastes and imports a .settai definition | Rare | Keep in Studio → Import |
| Studio import | Pick file | Opens Android file picker for a character definition | Rare | Keep in Studio → Import |
| Studio import | Cancel | Dismisses import | Confirm | Keep in Studio → Import |
| Studio | Open diary | Opens the current saved character's diary | Sometimes | Move primary entry to Characters → details → Diary; keep Studio shortcut only for saved characters |
| Studio | Save as new | Duplicates or saves the draft as a separate character | Sometimes | Keep in Studio ⋮ when editing an existing character |
| Studio | Save & use | Saves draft and selects the character | Sometimes | Keep as primary Studio action |
| Studio editor tabs | Basics / Face / Body / Style / Powers / Personality | Switches between the editor sections | Sometimes | Keep Studio sections as standard tabs |
| Studio setup | Name field | Names the draft | Setup | Keep in Studio |
| Studio setup | Gender / age group | Chooses draft gender and age proportions | Setup | Keep in Studio |
| Studio setup | Upload a photo | Opens Android photo picker for offline analysis | Setup | Keep in Studio as the main photo flow |
| Studio setup | Quick-start preset chips | Applies one of the supplied starter looks | Setup | Keep in Studio → Quick start |
| Studio photo identity | Name | Corrects the name for the photo | Setup | Keep in Studio photo review |
| Studio photo identity | Gender and age choices | Corrects the photo analysis's suggested identity settings | Setup | Keep in Studio photo review |
| Studio photo identity | Done | Closes the identity sheet and keeps changes | Confirm | Keep in Studio photo review |
| Studio photo setup | Pick photo / Upload a photo / Use a different photo | Selects or replaces the source image | Setup | Keep one uploader action per state |
| Studio photo setup | Show photo beside the character | Compares source photo and draft | Sometimes | Keep in Studio photograph tools |
| Studio photo setup | Show face tools / Hide face tools | Expands or collapses fine adjustments | Sometimes | Keep under advanced face controls |
| Studio face tools | Body template choices | Chooses Slim, Mid-body, Athletic, Bulky, Zoom, Ironboy or Ninja | Sometimes | Keep in Studio → Body; link from photo review |
| Studio face tools | Face rendering mode and face shape | Controls how the head is rendered or shaped | Sometimes | Keep in Studio → Face |
| Studio face tools | Facial hair and eye style | Selects the beard/facial-hair and eye presets where available | Sometimes | Keep in Studio → Face |
| Studio face tools | Left, up, down and right arrows | Nudges face alignment | Sometimes | Keep in Studio → advanced face controls |
| Studio face tools | Minus, plus and Reset | Changes or resets face magnification and alignment | Sometimes | Keep in Studio → advanced face controls |
| Studio preview | 1× Full, 2× Upper, 3.5× Face, 5× Ultra | Changes preview magnification | Sometimes | Keep in Studio → preview |
| Studio preview | Reset view | Resets preview framing | Sometimes | Keep in Studio → preview |
| Studio preview | Split compare | Toggles the original-photo comparison | Sometimes | Keep in Studio → preview |
| Studio preview | 68-point mesh | Shows or hides editable face landmarks | Sometimes | Keep in Studio → advanced face controls |
| Studio preview | Fullscreen editor | Opens detailed face editing | Sometimes | Keep in Studio → advanced face controls |
| Fullscreen face editor | Gender/identity button | Reopens photo identity controls | Setup | Keep in Studio → face editor |
| Fullscreen face editor | Zoom choices / Side by side / Show mesh / drag toggle | Sets magnification, source comparison, landmarks and manipulation mode | Sometimes | Keep in Studio → face editor |
| Fullscreen face editor | Feature chips and tap or drag landmarks | Chooses and adjusts the hairline, brows, eyes, nose, mouth, jaw or chin | Sometimes | Keep in Studio → face editor |
| Fullscreen face editor | Arrows, width and height adjustments | Moves or resizes the selected region | Sometimes | Keep in Studio → face editor |
| Fullscreen face editor | Copy from photo | Samples colours from the source image | Sometimes | Keep in Studio → face editor |
| Fullscreen face editor | Reset face | Restores face shape defaults for the editor | Rare | Keep in Studio → face editor overflow |
| Fullscreen face editor | Cancel / Done | Discards or keeps the pending full-screen adjustments | Confirm | Keep in Studio → face editor |
| Studio body | Body build / Body width / Shoulder width / Age proportions | Tunes the draft body shape and proportions | Sometimes | Keep in Studio → Body |
| Studio appearance | Hair style and outfit selector | Applies the selected hairstyle or clothes preset | Sometimes | Keep in Studio → Appearance |
| Studio appearance | Skin, hair, outfit, pants and accent colours | Recolours the selected part in the preview | Sometimes | Keep in Studio → Appearance |
| Studio appearance | Glasses, cape, bindi, bow, jasmine and wings | Toggles the draft's accessories | Sometimes | Keep in Studio → Appearance |
| Studio powers | Flight & movement style | Chooses the draft's movement and flight pattern | Sometimes | Keep in Studio → Powers |
| Studio powers | Each available power checkbox/toggle | Enables or disables a custom character power | Sometimes | Keep in Studio → Powers |
| Studio powers | Select all / Top 4 / Only this | Applies a power selection preset or isolates one power | Sometimes | Keep in Studio → Powers |
| Studio behaviour | Playfulness, chattiness, curiosity, energy, boldness | Tunes Studio traits where the component is shown | Sometimes | Keep in Studio → Behaviour; selected character detail may link here for the same values |
| Studio behaviour | Diary and pinned memories | Opens diary controls from the Studio trait helper | Sometimes | Link to Characters → Diary where the helper is reachable |
| Studio AI helper | Configure AI / Turn on or off | Enables or configures the shared AI from the Studio helper where reachable | Setup | Move shared provider selection to Me → Brain; retain an inline link where needed |
| Studio AI helper | AI face modeling | Launches optional AI assisted face modelling with the configured brain where reachable | Rare | Keep in Studio → advanced photo tools; preserve the photo-processing consent and availability checks |
| Explore | Search features | Searches the old tile directory | Sometimes | Remove shortcut when relocated destinations are in place |
| Explore | All / Connect / Play & Shows / Focus & Care / Skills & Powers filters | Filters the tile directory | Sometimes | Remove obsolete filters with the Explore tab |
| Explore | Clear filters | Clears the old search and category | Sometimes | Remove obsolete reset with Explore |
| Explore | Friend chats | Opens the Friends UI | Often | Remove shortcut → Chats |
| Explore | Chat | Opens the companion AI conversation | Often | Remove shortcut → Chats → pinned AI |
| Explore | Skills | Lists companion abilities and their controls | Sometimes | Characters → details → Powers & skills |
| Explore | Diary | Opens the active companion's diary | Sometimes | Characters → details → Diary |
| Explore | Focus / Study Buddy | Starts a focus session with the character | Sometimes | Characters → details → Care |
| Explore | Calm Breathing | Starts a guided breathing session | Sometimes | Characters → details → Care |
| Explore | Night Campfire | Starts the calm campfire scene | Sometimes | Characters → Fun |
| Explore | Screen Hug | Starts a local comfort routine | Sometimes | Characters → details → Care |
| Explore | Cheer-up Sign | Starts a local encouraging sign animation | Sometimes | Characters → details → Care |
| Explore | Filter Coffee | Starts a local comfort coffee animation | Sometimes | Characters → details → Care |
| Explore | Mini-games | Opens the mini-game picker | Sometimes | Characters → Fun → Games |
| Explore | Slingshot Game | Opens the slingshot overlay game | Sometimes | Characters → Fun → Games |
| Explore | Screen Smash | Opens the screen-effect game after capture permission in Full | Sometimes | Characters → Fun → Games in Full |
| Explore | Record a 5s Clip | Makes a shareable companion clip | Sometimes | Characters → Fun → Clips |
| Explore | Two Phones | Opens the same-Wi-Fi two-phone feature | Rare | Characters → Fun → Two phones; keep separate from Friends invites |
| Explore | Shows | Opens the show library and scene editor | Sometimes | Characters → Fun → Shows |
| Explore | Start a Skit | Starts a companion skit | Sometimes | Characters → Fun → Shows |
| Explore | Use Superpower | Fires a character power with the overlay running | Sometimes | Characters → details → Powers |

## Me, app settings and Brain

| Screen | Option | What it does | Used often? | Proposed destination |
| --- | --- | --- | --- | --- |
| Main Settings | AI Engine & Providers | Opens the shared provider setup | Setup | Me → Settings → Brain |
| Main Settings | Chat & Voice | Opens speech and overlay bubble options | Sometimes | Me → Settings → Companion → Voice |
| Main Settings | Buddy & Moments | Opens proactive companion and timing options | Sometimes | Me → Settings → Companion → Behaviour |
| Main Settings | Personality & Memory | Opens autonomy, quips and AI-memory limits | Sometimes | Split entry into Companion → Behaviour and Storage & data → AI memory |
| Main Settings | Habits & Extras | Opens motion, greetings, weather and other automatic behavior | Sometimes | Me → Settings → Companion → Behaviour |
| Main Settings | Display & Overlay | Opens app theme, live wallpaper and climbing spots | Setup | Me → Settings → Companion → Display |
| Main Settings | Touch & Physics | Opens the shared motion settings | Sometimes | Me → Settings → Companion → Touch |
| Main Settings | Performance & Battery | Opens the same touch/rest panel | Setup | Me → Settings → Companion → Performance subsection of shared controls |
| Main Settings | Permissions & Privacy | Opens app permissions and Android settings links | Setup | Me → Settings → Profile & privacy → Permissions |
| Main Settings | Phone integrations | Opens phone features and capability settings | Setup | Me → Settings → Profile & privacy → Phone permissions |
| Main Settings | About Set-Tai | Opens version and build information | Rare | Me → Settings → About |
| Display | App appearance | Opens System, Light and Dark selection | Setup | Move a single theme selector to Me → Settings → Companion → Display |
| Display | Live wallpaper | Opens the wallpaper options | Setup | Me → Settings → Companion → Display |
| App appearance | System / Light / Dark | Sets the theme for app screens | Setup | Keep one shared selector in Me → Companion → Display |
| Legacy Settings appearance | Follow phone / Light / Dark | Changes the same theme from legacy Settings | Setup | Remove duplicate selector → Me → Companion → Display |
| Live wallpaper | Set as Live Wallpaper | Opens Android wallpaper picker | Sometimes | Me → Settings → Companion → Display |
| Live wallpaper | Edit Climbing Spots | Opens the climbing geometry editor | Rare | Me → Settings → Companion → Display |
| Live wallpaper | Wallpaper Background | Opens the background dialog | Sometimes | Me → Settings → Companion → Display |
| Wallpaper background dialog | Soft jungle, Deep green, Warm sand, Night blue, Dusk purple | Saves the chosen wallpaper preset | Sometimes | Keep in wallpaper background picker |
| Wallpaper background dialog | My own image | Opens Android image picker for a wallpaper background | Sometimes | Keep in wallpaper background picker |
| Wallpaper background dialog | Dismiss | Closes picker with current choice intact | Confirm | Keep with wallpaper background picker |
| App permissions | Manage overlay permission | Opens Android display over other apps permission | Setup | Me → Settings → Profile & privacy → Permissions |
| App permissions | Notification settings | Opens Android app notification channels | Setup | Me → Settings → Friends & visits → Notifications |
| App permissions | Notification access | Opens the separate Android notification-listener grant | Setup | Me → Settings → Profile & privacy → Permissions |
| App permissions | Allow notifications | Prompts for app notification permission on supported OS versions | Setup | Me → Settings → Friends & visits → Notifications |
| App permissions | Request battery exemption | Opens the battery optimization grant where Android allows it | Setup | Me → Settings → Companion → Performance |
| App permissions | App battery settings | Opens this app's Android battery restrictions panel | Setup | Me → Settings → Companion → Performance |
| About | Version, build, flavor and offline engine info | Displays environment and installed version | Rare | Keep in Me → Settings → About |
| About | Seven taps on version | Toggles the gated ChatGPT sign-in offering | Rare | Keep hidden in Me → Settings → About |
| About developer state | Sign in with ChatGPT | Opens the sign-in flow after developer switch permits it | Setup | Link to Me → Settings → Brain; retain the existing visibility gate |
| About | Help entry | Provides a canonical home for help and sample guidance | Proposed | Add under Me → Settings → About during the rebuild |
| Legacy Settings character | Select a character | Changes the companion via a preview and tap menu | Sometimes | Move to Characters → Gallery and Make main |
| Legacy Settings character | Wardrobe | Opens wardrobe for the selected companion | Sometimes | Remove duplicate entry → Characters → details → Outfits |
| Legacy Settings character | Character Studio | Opens Studio from app settings | Setup | Remove duplicate shortcut → Characters → + Create your own |
| Touch, motion & battery | Auto-rest | Sets how soon the overlay hides after idle time | Sometimes | Me → Settings → Companion → Performance |
| Touch, motion & battery | Come back out after I unlock the phone | Allows automatic reappearance on unlock | Sometimes | Me → Settings → Companion → Behaviour |
| Touch, motion & battery | Battery saver | Reduces update rate and spontaneous activity | Sometimes | Me → Settings → Companion → Performance |
| Touch, motion & battery | Let character roam | Enables movement along the screen edges | Sometimes | Me → Settings → Companion → Behaviour |
| Touch, motion & battery | Random comedy bits | Enables spontaneous gags | Sometimes | Me → Settings → Companion → Behaviour |
| Touch, motion & battery | Smooth animation (beta) | Enables enhanced motion effects | Setup | Me → Settings → Companion → Performance |
| Touch, motion & battery | Living reactions (beta) | Enables variation in touch responses | Setup | Me → Settings → Companion → Behaviour |
| Touch, motion & battery | Sound effects | Enables game and effect sounds | Sometimes | Me → Settings → Companion → Sound |
| Touch, motion & battery | Tilt vibration | Sets Off, Bumps only, or Bumps + rolling | Sometimes | Me → Settings → Companion → Touch |
| Touch, motion & battery | Touch feel | Enables gesture haptics | Sometimes | Me → Settings → Companion → Touch |
| Touch, motion & battery | Slingshot starts the game | Controls whether a held drag starts Slingshot | Sometimes | Me → Settings → Companion → Touch |
| Touch, motion & battery | Throw on fast flick | Enables the fast-flick throw | Sometimes | Me → Settings → Companion → Touch |
| Touch, motion & battery | Double-tap for power | Selects power or chat as the double-tap action | Sometimes | Me → Settings → Companion → Touch |
| Touch, motion & battery | Chat buttons | Controls the character's faint local chat and mic affordances | Sometimes | Me → Settings → Companion → Touch; Friends badge is a separate control |
| Companion settings | Size for the current character | A settings entry that opens the existing character-size control | Proposed | Link from Me → Settings → Companion to Characters → details → Size |
| Superpowers settings | Use powers by themselves | Sets Off, Sometimes, or Often for spontaneous powers | Sometimes | Me → Settings → Companion → Powers |
| Superpowers settings | Choose character powers | Opens the built-in selection or custom Studio | Sometimes | Link to Characters → details → Powers |
| Personality & memory | How independent | Sets overall autonomy | Sometimes | Me → Settings → Companion → Behaviour |
| Personality & memory | Open character diary | Opens the current character's memories | Sometimes | Remove duplicate shortcut → Characters → Diary |
| Personality & memory | Random AI quips | Enables generated spontaneous lines | Sometimes | Me → Settings → Companion → Behaviour |
| Personality & memory | How often | Sets the interval for spontaneous quips | Sometimes | Me → Settings → Companion → Behaviour |
| Personality & memory | Conversation memory | Sets how many AI exchanges are retained for conversation context | Rare | Me → Settings → Storage & data → AI memory |
| Personality & memory | Clear chat history | Calls the AI chat memory clear operation | Rare | Me → Settings → Storage & data → Clear AI chat memory, with a scoped confirmation |
| Buddy mode | How often it pipes up | Chooses Off, Chill, Buddy, or Chatterbox | Sometimes | Me → Settings → Companion → Behaviour |
| Buddy mode | Quiet from / to | Sets the hours when proactive companion chatter is suppressed | Sometimes | Me → Settings → Companion → Behaviour |
| Buddy mode | Proactive topic switches | Opts in or out of OTP, Deliveries & rides, Important people, Notification bursts, Break nudges, App quips, Chat-list digest, Battery, Greetings and Power jokes | Sometimes | Me → Settings → Companion → Behaviour; keep separate from Friends permissions |
| Buddy mode | Break nudge | Chooses the continuous usage threshold | Sometimes | Me → Settings → Companion → Behaviour |
| Buddy mode | Break-nudge apps | Edits monitored app package list | Rare | Me → Settings → Companion → Behaviour → Advanced |
| Buddy mode | Power entrances | Sets Off, Sometimes or Often | Sometimes | Me → Settings → Companion → Behaviour |
| Buddy mode | Phone moment switches | Controls charger in, charger out, fully charged, low battery, Wi-Fi connected, headphones and permission-gated screenshot reactions | Sometimes | Me → Settings → Companion → Behaviour |
| Chat & voice | Close the bubble chat | Sets 30 s, 1 min, 2 min, 5 min or manual close | Sometimes | Me → Settings → Companion → Voice |
| Chat & voice | Human pace | Animates replies word by word | Sometimes | Me → Settings → Companion → Voice |
| Chat & voice | Talking speed | Chooses Calm, Normal or Fast | Sometimes | Me → Settings → Companion → Voice |
| Chat & voice | Speak the answer when I asked by voice | Enables spoken replies to voice input | Sometimes | Me → Settings → Companion → Voice |
| Chat & voice | Use Google's voice popup | Uses Android speech recognition for the microphone shortcut | Setup | Me → Settings → Companion → Voice |
| Chat & voice | Speak all replies out loud | Enables speech for every AI reply | Sometimes | Me → Settings → Companion → Voice |
| Chat & voice | Turn on the Voice power | Enables the shared voice capability when needed | Setup | Link to Me → Settings → Profile & privacy → Permissions |
| Habits & extras | Eats notifications, Shake & tilt, Festivals & coffee break, Late-night sleep nag and Weather reactions | Independently enables each automatic behavior | Sometimes | Me → Settings → Companion → Behaviour; move Shake & tilt into Touch |
| Engagement | Friendship heart, Daily hello, Streak sulking, Goodnight and Daily mischief challenge | Independently enables each engagement behavior | Sometimes | Me → Settings → Companion → Behaviour |
| Phone powers | Companion skills | Opens a directory of permissions and errands | Sometimes | Link to Characters → details → Powers & skills |
| Phone powers | What can the companion do? | Opens special access and the capability list | Setup | Me → Settings → Profile & privacy → Phone permissions |
| Phone powers | Capability group switches | Enables each phone capability by category, including sensitive opt-ins | Setup | Canonical switches in Me → Settings → Profile & privacy → Phone permissions |
| Phone powers | Timers & alarms | Chooses Clock with fallback, Clock only, or Settai only | Setup | Me → Settings → Companion → Care |
| Phone powers | Recent actions log | Opens the local operations history | Rare | Me → Settings → Storage & data → Diagnostics |
| Recent actions log | OK | Closes the history dialog | Confirm | Keep in Diagnostics |
| Recent actions log | Clear | Clears the local actions log | Rare | Keep in Diagnostics with a scoped confirmation |
| Proposed Friends settings | Quiet times for friend visits | Would defer Friends visits during user-defined hours | Proposed | Me → Settings → Friends & visits; needs its own policy review |
| Proposed storage settings | Friends history retention control | Would expose or allow adjustment of the phone's 90-day and 1,000-per-friend limit | Proposed | Me → Settings → Storage & data; keep separate from AI memory and server read expiry |
| Proposed storage settings | Clear Friends chat history on phone | Would explicitly delete local Friends history by a chosen scope | Proposed | Me → Settings → Storage & data; define scope and sync behavior before building |
| Give a brain screen | Sign in with ChatGPT | Starts account authorization when the entry is offered | Setup | Me → Settings → Brain → ChatGPT |
| Give a brain screen | Use ChatGPT | Selects the signed-in provider | Setup | Me → Settings → Brain → ChatGPT |
| Give a brain screen | Sign out | Revokes the app session and falls back to Cloud | Rare | Me → Settings → Brain → ChatGPT |
| Give a brain screen | Use Set-Tai Cloud | Selects the built-in cloud provider | Setup | Me → Settings → Brain |
| Give a brain screen | Set it up / Brain settings | Opens installed/downloadable on-device model settings | Setup | Me → Settings → Brain → On-device models |
| Give a brain screen | Turn the brain on / Done | Enables the default brain when off or closes the selection | Setup | Keep one Brain enable control in Me |
| Brain & AI settings | Sign in with ChatGPT / Open ChatGPT brain | Opens the same ChatGPT sign-in or selection route | Setup | Remove duplicate shortcut → Me → Brain → ChatGPT |
| Brain picker | Set-Tai Cloud radio | Activates the built-in cloud provider | Setup | Keep one provider choice in Me → Brain |
| Brain picker | Installed model radios | Chooses a downloaded model | Setup | Keep in Me → Brain → On-device models |
| Brain picker | Saved own-key provider radios | Chooses a previously configured provider and model | Setup | Keep in Me → Brain → Advanced providers |
| Brain picker | Off | Uses canned replies and local commands | Setup | Keep in Me → Brain |
| Brain picker | On-device model | Opens the model catalog and import controls | Setup | Keep in Me → Brain → On-device models |
| Brain picker | My own key | Opens advanced provider setup | Setup | Keep in Me → Brain → Advanced providers |
| Set-Tai Cloud | Cloud also writes the automatic lines | Enables cloud-generated background lines | Sometimes | Me → Settings → Brain → Cloud behavior |
| Set-Tai Cloud | Test the brain | Runs a connection test | Rare | Me → Settings → Brain → Cloud |
| Advanced provider | Provider | Selects Gemini, OpenRouter, Groq, OpenAI, xAI, Anthropic or a custom OpenAI-compatible server | Setup | Me → Settings → Brain → Advanced providers |
| Advanced provider | API key | Enters or replaces a saved key | Setup | Keep masked in Me → Brain → Advanced providers |
| Advanced provider | Model | Sets the provider model ID | Setup | Keep in Me → Brain → Advanced providers |
| Advanced provider | Server base URL | Sets a custom server address when supported | Setup | Keep in Me → Brain → Advanced providers |
| Advanced provider | Pick model from my account | Queries the supported provider's available models | Setup | Keep in Me → Brain → Advanced providers |
| Advanced provider | Save & test | Saves the configuration and starts a test or model selection | Setup | Keep as primary action in provider setup |
| Model picker | Model row / Cancel | Sets a returned model or dismisses the picker | Confirm | Keep in Me → Brain → Advanced providers |
| On-device models | Download catalog radio choices | Picks a catalog model and uses it if already installed | Setup | Keep in Me → Brain → On-device models |
| On-device models | Hugging Face token | Enters the optional token for gated models | Setup | Keep masked in Me → Brain → On-device models |
| On-device models | Download | Starts the selected model download | Setup | Keep as primary action in Me → Brain → On-device models |
| On-device models | Open model page on Hugging Face | Opens provider page and license information | Setup | Keep in Me → Brain → On-device models |
| On-device models | Cancel download | Cancels a pending download | Rare | Keep in Me → Brain → On-device models |
| On-device models | Import a model file | Opens Android picker for a local .litertlm file | Setup | Keep in Me → Brain → On-device models |
| On-device models | Use | Activates the chosen installed file | Setup | Keep in Me → Brain → On-device models |
| On-device models | Delete | Removes an installed file and resets active selection if applicable | Rare | Keep in model overflow and add a named confirmation |
| On-device models | Use GPU | Selects GPU inference | Setup | Keep in Me → Brain → On-device models |
| On-device models | Let the on-device brain use phone powers | Enables command handling for that brain | Setup | Keep in Me → Brain; retain permission checks |
| On-device models | Test on-device brain | Sends the test prompt to the chosen on-device model | Rare | Keep in Me → Brain → On-device models |
| Offline Rust tester | Prompt field / Ask the offline brain | Runs a local test for the built-in Rust assistant | Rare | Keep as diagnostics under Me → Brain |
| Background AI | Off / Gentle / Fast | Sets background AI activity | Sometimes | Me → Settings → Brain → Background behavior |
| Studio Give Brain dialog | Brain on | Toggles the same global AI enabled state | Setup | Move to Me → Brain; Studio links to it |
| Studio Give Brain dialog | Advanced own API key / Provider / API key / Model | Exposes the shared provider configuration from Studio | Setup | Remove duplicate setup controls → Me → Brain → Advanced providers |
| Studio Give Brain dialog | Save key, turn Brain on & test | Saves the shared setup and makes a test call | Setup | Use the same primary control in Me → Brain → Advanced providers |
| Studio Give Brain dialog | AI-model my companion now | Runs the optional Studio-specific modelling action after setup | Rare | Keep in Studio → Face tools |
| Studio Give Brain fallback | Enable Brain / Brain OFF | Older native enable and disable controls where fallback is used | Setup | Route to Me → Brain's shared enable control |
| Studio Give Brain fallback | Advanced key fields / Save Key, Enable Brain & Test Connection | Older native provider setup | Setup | Route to Me → Brain → Advanced providers |
| Studio Give Brain fallback | Full Brain Settings / Done | Opens real Settings or closes the setup dialog | Confirm | Link to Me → Brain and reuse dismiss control |

## Companion tools, permissions and supporting screens

| Screen | Option | What it does | Used often? | Proposed destination |
| --- | --- | --- | --- | --- |
| Care tools | Water switch / How often | Enables water reminders and sets 30, 60, 90 or 120 minutes | Sometimes | Characters → details → Care |
| Care tools | Tablet switch / Time | Enables a daily tablet reminder and opens its time picker | Sometimes | Characters → details → Care |
| Care tools | Eye break switch / How often | Enables eye-break reminders and sets their interval | Sometimes | Characters → details → Care |
| Care tools | Neck stretch switch / How often | Enables neck stretch reminders and sets their interval | Sometimes | Characters → details → Care |
| Care tools | Reminder switch / In | Sets a one-time reminder after 5, 10, 15, 30 or 60 minutes | Sometimes | Characters → details → Care |
| Care time dialog | Time picker / Save / Cancel | Edits and saves or dismisses the scheduled time | Confirm | Keep in Characters → Care |
| Choose powers | Each built-in power switch | Enables an available power; the signature power stays enabled | Sometimes | Characters → details → Powers |
| Choose powers | All powers on | Restores all of the character's powers | Rare | Keep in Powers |
| Choose powers | Done | Closes the selected character's power picker | Confirm | Keep in Powers |
| Skills | Allow Usage Access | Opens Android access for guided errands and context | Setup | Canonical permission in Me → Profile & privacy |
| Skills Full screen agent | Open Android Accessibility settings | Opens the Full-only screen-agent grant | Setup | Keep under Me → Profile & privacy in Full |
| Skills Full screen agent | Allow Usage Access (optional) | Opens the same usage-access setting from Full agent setup | Setup | Route to the canonical permission in Me → Profile & privacy |
| Skills | All errands, powers & permissions | Links to the detailed capability and permission list | Setup | Keep a link from Characters → Powers & skills to Me → Profile & privacy |
| Skills | World senses & phone powers switches | Toggles capabilities by group | Setup | Remove duplicated switches → link to Me → Profile & privacy → Phone permissions |
| Skills | Wake-up alarm | Edits the same clock mode as Timers & alarms | Setup | Remove duplicate selector → Me → Companion → Care |
| Skills | Daily habits & routines | Opens automation rules and reminders | Sometimes | Characters → Care → Routines |
| Skills | What the companion remembers | Opens remembered-user facts | Sometimes | Canonical in Me → Storage & data → Remembered facts |
| Skills | The companion's own diary | Opens the active character diary | Sometimes | Characters → details → Diary |
| Skills | Reported replies | Opens local AI feedback entries | Rare | Me → Storage & data → AI feedback |
| Skills | Recent actions & mind log / OK / Clear | Shows or clears the local diagnostic log | Rare | Me → Storage & data → Diagnostics |
| Capabilities | Allowed switch per category | Controls Phone status, Clock, Sound/DND, Display, Connectivity, Media, Torch, Apps, Communications, Screen agent, Notifications, Memory, Routines, Voice, Web, Phone doctor, and Calendar/contacts | Setup | Put one switch per available category in Me → Profile & privacy → Phone permissions |
| Capabilities | Grant for a gated capability | Opens Android grant for modify system settings, Do Not Disturb, notification access, posting notifications, accessibility, usage access, location, calendar, contacts or microphone as required | Setup | Keep next to each category in the same permissions section |
| Capabilities | Reported replies | Opens locally reported AI replies | Rare | Remove duplicate entry → Me → Storage & data → AI feedback |
| Capabilities Full accessibility dialog | I agree, open settings / Not now | Accepts or dismisses the Full-only screen-agent explanation | Confirm | Keep in Me → Profile & privacy in Full |
| Screen-agent preferences (Full) | Ask before every tap | Sets the tap-confirmation preference while retaining enforced confirmations for sensitive actions | Setup | Keep grouped under Me → Settings → Profile & privacy → Screen access in Full |
| Screen-agent preferences (Full) | More apps to block | Adds apps to the screen-agent deny list | Rare | Keep under Me → Profile & privacy → Screen access in Full |
| Screen-agent preferences (Full) | Allow anyway | Edits the separate screen-agent exception field; this is unrelated to Friends blocks | Rare | Keep under advanced Full screen access with the existing safety gates |
| Capabilities helper | App permissions link | Opens Android permission details when the current capability needs them | Setup | Keep in the relevant capability card |
| Capability Memory helper | Open notebook | Opens the remembered-facts screen | Sometimes | Link to Me → Storage & data → Remembered facts |
| Capability Routines helper | Open routines | Opens routine controls | Sometimes | Link to Characters → Care → Routines |
| Capability Voice helper | Speak replies out loud | Sets the same speech setting as Chat & voice | Sometimes | Remove duplicate switch → Me → Companion → Voice |
| Capability Voice helper | Test voice | Plays a sample greeting | Rare | Me → Settings → Companion → Voice |
| Capability Web helper | Optional search URL | Sets a custom search endpoint where that helper is shown | Rare | Me → Settings → Brain → Advanced web settings |
| Remembered facts | Remember field / Remember this | Adds a fact to the user's AI notebook | Sometimes | Me → Storage & data → Remembered facts |
| Remembered facts | Delete | Removes the selected fact | Rare | Keep on fact row options |
| Remembered facts | Forget everything | Opens confirmation for clearing the notebook | Rare | Keep in Remembered facts overflow |
| Remembered facts | Forget all / Cancel | Confirms or cancels notebook deletion | Confirm | Keep with the notebook action and scoped wording |
| Routines | Routine input | Describes a schedule or trigger in text | Sometimes | Characters → Care → Routines |
| Routines | Check | Previews the parsed routine or reports that it could not be understood | Sometimes | Keep as a secondary Routines action |
| Routines | Save | Parses and stores a valid routine | Sometimes | Keep as the primary Routines action |
| Routines | Routine enabled switch | Turns that routine on or off | Sometimes | Keep in Routines |
| Routines | Delete | Removes that routine | Rare | Keep in Routines overflow or individual row |
| Character diary | Settings | Opens Behaviour and Memory & privacy chips | Sometimes | Keep in Characters → Diary |
| Character diary settings | Behaviour | Shows character traits and reset controls | Sometimes | Reuse Characters → details → Behaviour panel |
| Character diary settings | Memory & privacy | Shows retention and memory deletion options | Rare | Keep in Characters → Diary settings |
| Character diary | Add memory | Starts writing a pinned memory or rule | Sometimes | Keep as primary action in Characters → Diary |
| Add diary memory | Memory or rule field, Save & pin, Cancel | Saves a local pinned entry or dismisses the editor | Sometimes | Keep in Characters → Diary → Add |
| Character diary settings | Clear unpinned memories / Clear / Cancel | Confirms scoped deletion of the character's unpinned history | Rare | Keep in Characters → Diary settings; link from Me → Storage & data |
| Character diary | Mood / Hide mood | Expands or collapses character state indicators | Sometimes | Keep in Characters → Diary |
| AI feedback list | Per-report share/export | Opens the existing share flow for that recorded reply | Rare | Me → Storage & data → AI feedback → row options |
| AI feedback list | Delete report | Removes the local AI feedback entry | Rare | Keep in AI feedback → row options |
| AI feedback list | Delete all | Clears local AI feedback | Rare | Keep in AI feedback overflow with scoped confirmation |
| Wallpaper spots editor | Tap spot / drag body / drag corner | Selects, moves or resizes the climbing region | Sometimes | Me → Companion → Display → Live wallpaper |
| Wallpaper spots editor | Add spot | Adds a climbing region | Sometimes | Keep in editor |
| Wallpaper spots editor | Delete | Removes the selected region from the draft | Sometimes | Keep in editor overflow or context controls |
| Wallpaper spots editor | Guide image | Picks an alignment image using Android's picker | Rare | Keep in editor |
| Wallpaper spots editor | No guide | Clears the alignment image | Rare | Keep in editor |
| Wallpaper spots editor | Cancel / Save | Leaves the editor or applies the layout for the current orientation | Confirm | Keep in editor |
| Live wallpaper gesture | Touch companion / home-screen Bring back | Interacts with the wallpaper companion or opens the normal launcher path | Sometimes | Keep contextual wallpaper controls; canonical configuration in Me → Companion → Display |
| Alarm ringing screen | I'm awake! (Stop drumming) | Dismisses the alarm and stops its sound | Confirm | Keep as primary action on the Android alarm surface |
| Alarm notification | Open ring / Stop | Opens the alarm UI or clears the current ringing action through Android | Confirm | Keep on the system alarm surface |
| Android access and consent | System Allow, Deny, Back, app picker and file/photo picker | Grants access or completes a system selection for optional features | Setup | Keep OS dialogs at each related action; link permissions from Me where appropriate |

## Overlay, AI chat and notifications

| Screen | Option | What it does | Used often? | Proposed destination |
| --- | --- | --- | --- | --- |
| Floating companion | Tap / hold / double-tap / drag / fling and body touch gestures | Pets, opens controls, opens chat or powers depending on settings, and moves the companion | Often | Keep core gestures; surface explanations in Characters → details → Help |
| Floating companion | Chat shortcut (left) | Opens AI bubble chat when the local button is enabled | Often | Keep contextual AI chat shortcut |
| Floating companion | Microphone shortcut (right) | Starts speech input with the configured provider | Often | Keep contextual voice shortcut |
| Floating companion | Friends chat icon with unread badge | Opens compact Friends inbox | Often | Keep contextual shortcut to the shared Chats experience |
| Floating companion | Hidden edge tab tap and drag | Brings back or repositions the hidden companion | Often | Keep as core overlay gesture |
| Floating companion onboarding | Try gesture prompts / Skip | Teaches taps, holds and other companion interactions | Setup | Keep on first overlay start; replay link in Me → About → Help |
| Floating companion | Friendship heart | Opens companion bond, challenge, progress and perk info | Sometimes | Keep contextual; not the Friends mutual-message streak |
| Floating companion | Quit / confirm / cancel | Stops the overlay after confirmation or returns to the character | Rare | Keep as available stop control and in Characters → details |
| Floating companion | Hide | Tucks the overlay behind the nearest screen edge | Sometimes | Keep in overlay ⋮ as a reversible hide action |
| Overlay ring | Powers group | Opens enabled character powers | Sometimes | Keep contextual action sheet; configure in Characters → Powers |
| Overlay powers | Individual powers / Random | Fires a chosen or random enabled ability | Sometimes | Keep as contextual action without a Settings trip |
| Overlay powers | Choose | Opens the power selection screen for that character | Sometimes | Link to Characters → details → Powers |
| Overlay powers | Do it / Later (battery saver prompt) | Runs or defers the power when warned | Confirm | Keep with that contextual power |
| Overlay ring | Games group | Opens local games | Sometimes | Keep shortcut to Characters → Fun → Games |
| Overlay games | Slingshot | Starts the slingshot game | Sometimes | Keep contextual shortcut to the same Games destination |
| Overlay games | Smash | Launches screen-capture game in Full only | Sometimes | Keep Full-only under Games |
| Overlay games | Bananas | Starts the banana mini-game | Sometimes | Keep in Games |
| Overlay games | Eat screen | Plays the screen-eating effect where capture is available | Sometimes | Keep only where the build supports it under Games |
| Overlay ring | Show group | Offers skits, shows and capture features | Sometimes | Keep contextual shortcuts and list the full tools in Characters → Fun |
| Overlay show | Start show | Starts a character chase show on the screen | Sometimes | Keep in Characters → Fun → Shows and contextual menu |
| Overlay show | Shows | Opens show library and editor | Sometimes | Link to Characters → Fun → Shows |
| Overlay show | Record | Makes a five-second companion clip | Sometimes | Keep in Characters → Fun → Clips and contextual menu |
| Overlay show | Photobomb | Starts the camera pose sequence | Sometimes | Keep in Characters → Fun; distinguish preview from Full-only Snap |
| Overlay photobomb prompt | Snap with me / Later | Offers supported screen capture or defers it | Sometimes | Keep Snap available in Full under Fun with its consent |
| Overlay ring | Modes group | Opens sleep, focus, breathing and comfort actions | Sometimes | Keep contextual shortcuts under Care |
| Overlay modes | Sleep | Makes the current companion sleep | Sometimes | Keep in overlay ⋮ and Characters → Care |
| Overlay modes | Study | Starts the 25-minute focus companion | Sometimes | Keep in Characters → Care with overlay shortcut |
| Overlay modes | Breathe | Starts the breathing companion | Sometimes | Keep in Characters → Care with overlay shortcut |
| Overlay modes | Hug | Runs the local comfort hug | Sometimes | Keep in Characters → Care and distinguish from the Friends action |
| Overlay modes | Cheer | Runs the local sign-card routine | Sometimes | Keep in Characters → Care |
| Overlay modes | Coffee | Runs the local coffee routine | Sometimes | Keep in Characters → Care |
| Overlay ring | Tools group | Opens the care reminders | Sometimes | Keep contextual shortcuts under Characters → Care |
| Overlay tools | Water, Tablet, Eye break and Neck stretch | Toggles the respective reminder with shared care settings | Sometimes | Keep contextual controls for the same underlying Care tool states |
| Overlay tools | Reminder and minute chips | Starts a one-off reminder with a chosen duration | Sometimes | Keep contextual and link to Characters → Care |
| Overlay ring | Access group | Opens chat, mic and permission-backed tools | Sometimes | Keep contextual overlay actions with links to Me for permission setup |
| Overlay access | Chat | Starts the AI bubble conversation | Often | Keep in overlay; canonical inbox entry remains Chats → pinned AI |
| Overlay access | Mic | Starts the AI voice interaction | Often | Keep in overlay |
| Overlay access | Screen | Requests Full-build screen context after matching permission | Rare | Keep Full-only and preserve permission and confirmation |
| Overlay access | Notifications | Displays What I missed with listener access | Sometimes | Keep contextual; permission in Me → Profile & privacy |
| Overlay ring | Back / More / Next / tap outside | Navigates menus, power pages, or dismisses menu | Confirm | Use back and dismiss in standard contextual sheets |
| Older overlay menu items | Settings, Funny, Dance, Wardrobe, Switch, Thinking?, Focus, Breathe, Skit, Comfort and App tip | Catalog entries used by optional/older menu and contextual paths where reachable | Sometimes | Keep underlying actions at Settings, Characters, Care or Fun; review stale shortcut paths separately |
| Overlay AI bubble | Enter response / Send / advance pages | Composes or moves through a local reply | Often | Keep contextual AI chat controls |
| Overlay AI bubble | Stop thinking / close / tap outside | Cancels or dismisses the appropriate active reply state | Often | Keep in overlay and match the full AI chat control |
| Overlay AI bubble | Yes / No | Accepts or rejects a proposed phone action | Confirm | Keep prompt and scope next to the proposed action |
| Overlay AI bubble | Allow mic / Google voice / Later | Requests mic access, chooses alternative recognition, or dismisses | Setup | Keep contextual access prompt and link to Me → Companion → Voice |
| Overlay AI voice loop | Stop listening, send on tap, type, or close | Ends listening or sends the captured text | Often | Keep mic stop and dismiss accessible |
| Overlay proactive prompt | Topic chips and App tip choices | Triggers available Worth it, Cheaper, duration, summary or help actions where permitted | Sometimes | Keep contextual in Chats or the overlay and retain permission gates |
| Overlay proactive prompt | Later, tuck back, or snooze | Dismisses or delays the specific prompt | Confirm | Keep inline with the prompt |
| Overlay sleep reminder | Okay, sleeping / Snooze 20 min | Acknowledges or temporarily defers the reminder | Sometimes | Keep contextual; behavior switch in Companion |
| Overlay What I missed | Allow notifications / Preview card / Later | Requests Android listener permission, shows a demo, or dismisses the explanation | Setup | Keep contextual with link to Me → Profile & privacy |
| Overlay notification card | Notification row | Opens the relevant app or notification | Sometimes | Keep on overlay card |
| Overlay notification card | Close / scroll up / scroll down | Dismisses the card or navigates longer summaries | Sometimes | Keep on overlay card with accessible scroll controls |
| Overlay notification card | Clear all | Dismisses Android notifications when the listener is active or clears the local summary fallback | Rare | Keep on card, label the data scope |
| Overlay notification card | AI recap | Runs an AI summary when configured | Sometimes | Keep on card with the existing AI and permission boundaries |
| Floating Friends panel | Pick friend / pinned AI / Back / Close | Switches conversation, opens AI, or dismisses the popup | Often | Reuse Chats list and thread components in the panel |
| Floating Friends panel | Send, quick actions, action picker, Replay and friend options | Uses the shared thread controls while floating | Often | Reuse Chats composer/actions/safety with compact sizing |
| Incoming visitor | Tap to reply | Opens the correct friend chat in the floating panel | Often | Keep on the visitor |
| Incoming visitor | Hold to send a heart | Sends a quick heart to the visitor's account | Sometimes | Keep on the visitor |
| Incoming visitor | Friend options ⋯ | Opens block/report safety controls for the visitor's account | Rare | Keep accessible during a visit |
| Incoming visitor | Dismiss visit | Closes the current presentation | Sometimes | Keep on the visitor |
| Incoming visitor | Waiting envelope | Shows deferred or unread visits at the edge and opens Chats when touchable | Sometimes | Keep edge notice and busy-screen policy |
| Friends notification | Tap per-friend notification | Opens that friend thread for a supported locked or companion-off delivery | Sometimes | Keep system shortcut to Chats |
| Companion foreground notification | Tap banner / Chat / Dance / Stop | Opens the app or triggers local companion commands | Sometimes | Keep OS controls; Dance here is local, distinct from sending Dance |
| Full AI chat | Header brain status, quick prompts and context chips | Shows selected brain and offers generated shortcuts or brain setup by state | Sometimes | Keep concise status and active prompts in Chats → pinned AI |
| Full AI chat | Message input and Send | Sends a typed AI conversation turn | Often | Keep primary composer action |
| Full AI chat | Microphone | Uses system or overlay speech recognition when permission is available | Sometimes | Keep in composer |
| Full AI chat | Attachment button / Photo / Document | Opens Android picker for a supported AI attachment | Sometimes | Keep in composer, separate from Friends text and actions |
| Full AI chat | Remove pending attachment | Clears the staged item before sending | Sometimes | Keep in composer attachment preview |
| Full AI chat | Yes / No for phone command | Confirms or rejects the proposed action | Confirm | Keep beside the request |
| Full AI chat | Report this reply | Saves an AI reply report in local feedback | Rare | Keep on message options; manage reports through Me → Storage & data |
| Floating AI panel | Close | Dismisses the popup without stopping the companion | Often | Keep in popup header |
| Attachment handoff | Android Photo / Document, picker Cancel | Returns to the AI composer with the selected supported file or cancels | Sometimes | Keep route in Chats → AI composer |
| Google voice handoff | Start recognition, accept or cancel Android popup | Returns recognized words to the active AI chat | Sometimes | Keep system prompt and return path |

## Fun and local two-phone play

| Screen | Option | What it does | Used often? | Proposed destination |
| --- | --- | --- | --- | --- |
| Games picker | Catch bananas | Starts the banana-catching game | Sometimes | Characters → Fun → Games, with contextual launch |
| Games picker | Staring contest | Starts a timed stare against the companion | Sometimes | Characters → Fun → Games |
| Games picker | Rock paper scissors | Starts the hand-choice game | Sometimes | Characters → Fun → Games |
| Catch bananas | Move and tap to catch | Controls the active catch game | Sometimes | Keep in game |
| Staring contest | Tap to blink/end the stare | Ends the player's current stare | Sometimes | Keep in game |
| Rock paper scissors | Rock, Paper, Scissors | Picks the player's hand | Sometimes | Keep in game |
| Common mini-game result | Again! | Starts another round | Sometimes | Keep in game result |
| Common mini-game result | Enough | Leaves the result or stops playing | Confirm | Keep in game result |
| Slingshot | Pull, aim and release | Launches the active character | Sometimes | Keep as main game gesture |
| Slingshot | Selected power | Shows/uses the available game ability through the game controls | Sometimes | Keep in game |
| Slingshot | Previous / Next level | Chooses an unlocked stage | Sometimes | Keep level selector |
| Slingshot | Close | Finishes the overlay game | Confirm | Keep consistent close icon with an accessibility label |
| Slingshot result | Play again / Play level | Restarts at the selected level | Sometimes | Keep as primary result action |
| Slingshot result | Done | Closes results and returns to the overlay | Confirm | Keep on results |
| Screen Smash Full | Android capture prompt | Allows a one-time background image for the game | Setup | Keep contextual consent in Full build |
| Screen Smash Full | Tap, swipe, and in-game power buttons | Cracks the game copy or triggers effects | Sometimes | Keep in Characters → Fun → Screen Smash in Full |
| Screen Smash Full result | Again | Restarts the game | Sometimes | Keep on results |
| Screen Smash Full result | Done / Back | Exits and reveals the companion again | Confirm | Keep in game |
| Photobomb Full | Android capture selection, Snap and Cancel | Captures and saves the posed screen when allowed | Sometimes | Keep under Fun → Clips & photos in Full; keep the playful pose distinct from capture |
| Clips | Record / notification or share chooser when available | Renders or shares the companion's short animation | Sometimes | Characters → Fun → Clips |
| Shows library | Play on a built-in or saved show | Opens animation playback | Sometimes | Characters → Fun → Shows |
| Shows library | Delete saved show | Deletes a local custom script | Rare | Move to each show ⋮ and add clear confirmation |
| Shows guide | Show the guide / Hide the guide | Expands or collapses the tutorial | Rare | Move to Shows → Help |
| Shows templates | Choose Say hello, The chase, Magic duel, Laddu fight, Surprise!, or Sorry, friend | Opens the corresponding show setup sheet | Sometimes | Keep in Characters → Fun → Shows → Make a show |
| Shows template editor | Show name | Names the scene | Sometimes | Keep in template editor |
| Shows template editor | Cast chooser and template-specific text fields | Sets characters, lines or other inputs for the chosen template | Sometimes | Keep in template editor |
| Shows template editor | Play it now | Previews the assembled scene immediately | Sometimes | Keep as primary template action |
| Shows template editor | Save to my shows | Saves the generated script to the library | Sometimes | Keep in template editor |
| Shows template editor | Open in the script editor | Transfers the generated script into manual editing | Rare | Keep in template overflow |
| Shows AI writer | What happens? | Describes a story to generate | Sometimes | Keep in Shows → Create a show |
| Shows AI writer | Example chips | Fills the description with a sample prompt | Sometimes | Keep under the empty description |
| Shows AI writer | Write my show / Write a new one | Requests a generated script using the configured brain | Sometimes | Keep as primary AI write action |
| Shows AI writer | Preview | Plays the generated script | Sometimes | Keep on completed draft |
| Shows AI writer | Save to my shows | Saves the AI-generated draft | Sometimes | Keep on completed draft |
| Shows AI writer | Change it field / Change it button | Applies a revision request to the draft | Sometimes | Keep on completed draft |
| Shows AI writer | Open in the script editor | Transfers the draft to manual editing | Rare | Keep in completed draft overflow |
| Shows advanced editor | Open script editor, links and files / Hide | Expands or collapses manual tools | Rare | Move under one Shows advanced entry |
| Shows advanced editor | Script field | Edits a local show script | Rare | Keep in advanced editor |
| Shows advanced editor | Save & play | Saves and starts the typed script | Rare | Keep as primary advanced action |
| Shows advanced editor | Save | Saves the typed script to the library | Rare | Keep as secondary action |
| Shows advanced editor | Link field / Fetch link | Reads a show text file from HTTPS into the editor | Rare | Keep in advanced editor |
| Shows advanced editor | Pick a .show / .txt file | Imports via Android document picker | Rare | Keep in advanced editor |
| Show playback stage | Tap and close controls | Dismisses or interacts with the active show at its touch targets | Sometimes | Keep controls with playback and use a common close affordance |
| Two phones | Show a code | Starts a local waiting session on this phone | Rare | Characters → Fun → Two phones |
| Two phones | Find the other phone | Discovers a peer on the local network | Rare | Keep in Two phones |
| Two phones | Join discovered phone | Selects a peer and opens code entry | Rare | Keep in Two phones |
| Two phones | Join by address | Opens local address and code entry | Rare | Keep in Two phones advanced entry |
| Two phones | Address and code fields / Join / Cancel | Initiates or dismisses a local connection attempt | Rare | Keep in Two phones |
| Two phones | Accept / Reject | Responds to an incoming local pairing request | Rare | Keep local confirmation in Two phones |
| Two phones | Stop / unpair | Ends the local pairing session | Rare | Keep in Two phones |
| Two phones | Wave | Sends the local wave effect | Rare | Keep in Two phones controls |
| Two phones | Jump left / Jump right | Transfers the animation in the chosen direction | Rare | Keep in Two phones controls |
| Two phones | Silly fight | Starts the paired fight effect | Rare | Keep in Two phones controls |
| Two phones | Dance together | Starts local synchronized dancing | Rare | Keep in Two phones controls |

## Source coverage and variants

The review traces the shipping **Play** build and the **Full** test flavor. Play removes the screen-agent AccessibilityService, Screen Smash and capture-backed selfie activities, and the exemption/full-screen-intent permissions listed in its overlay manifest. A shared screen can still render a generic permission link or a fallback without granting the Full capability. The preview build changes the Android package for side-by-side testing. The debug pose-sheet receiver is shell-triggered and has no in-app button. Android renders the final system prompts and pickers.

The launcher and all 24 activities declared in the main manifest are mapped below. The tables also cover shared panels, widgets, notification actions, guest invite handoffs, and floating windows. The Friends Worker serves the owner dashboard, and the desktop app has its own navigation.

| Manifest activity | Inventory coverage |
| --- | --- |
| `SettaiDesignActivity` | Navigation, Chats, Characters, Create, Explore and the main Settings routes |
| `CareToolsActivity` | Care reminder settings and time picker |
| `BrainActivity` | Give a brain and ChatGPT authorization launch |
| `GoogleVoiceActivity` | Google voice handoff |
| `AttachActivity` | AI photo and document attachment handoff |
| `ChatActivity` | AI chat host and shared ChatPanelView controls |
| `SettingsActivity` | Legacy Settings cards, provider/model settings and Give Brain dialog |
| `SpotsEditorActivity` | Wallpaper spots editor |
| `CapabilitiesActivity` | Special access, capability toggles and per-capability controls |
| `RingActivity` | Active alarm screen |
| `SmashActivity` | Full screen capture consent and Screen Smash |
| `SelfieShotActivity` | Full Photobomb capture handoff |
| `MemoryActivity` | Remembered facts and notebook deletion |
| `ReportsActivity` | Local AI feedback list |
| `WardrobeActivity` | Character outfits and accessory styles |
| `FriendVisitsActivity` | Friend chat entry, notification/invite routing and sample visits |
| `VisitLinkActivity` | Verified invite link handoff |
| `PairActivity` | Local Wi-Fi pairing and actions |
| `RoutinesActivity` | Routine creation and maintenance |
| `DiaryActivity` | Character diary, traits and memory controls |
| `ShowsActivity` | Show library, templates, AI writer and manual editor |
| `PowerChoiceActivity` | Per-character power selection |
| `SkillsActivity` | Guided errands, optional screen agent, routines and diagnostics |
| `CompanionStudioActivity` | Photo-to-character editing, import/export and save |

Source entry points for spot checks:

- [Main Android manifest](../app/src/main/AndroidManifest.xml) · [Play overlay](../app/src/play/AndroidManifest.xml) · [Debug overlay](../app/src/debug/AndroidManifest.xml)
- [Main tabs and Settings routes](../app/src/main/java/com/combo/monkeycompanion/ui/SettaiDesignActivity.kt) · [Friends inbox and thread](../app/src/main/java/com/combo/monkeycompanion/visits/FriendChats.kt) · [Discovery and safety](../app/src/main/java/com/combo/monkeycompanion/visits/VisitSocial.kt)
- [Studio](../app/src/main/java/com/combo/monkeycompanion/ui/CompanionStudioActivity.kt) · [Detailed Settings and Give Brain](../app/src/main/java/com/combo/monkeycompanion/ui/SettingsActivity.kt) · [Provider chooser](../app/src/main/java/com/combo/monkeycompanion/ui/BrainActivity.kt)
- [Overlay input and menus](../app/src/main/java/com/combo/monkeycompanion/overlay/MonkeyView.kt) · [Overlay ring catalog](../shared/src/main/kotlin/com/combo/monkeycompanion/brain/LongPressMenu.kt) · [Floating inbox host](../app/src/main/java/com/combo/monkeycompanion/visits/FloatingChatPanel.kt)
