VELTRIX CLIENT (Fabric, Minecraft 1.21.4)

BUILD (once)
1. Install Java 21 (JDK) and Gradle 8.12.
2. Unzip, open a terminal in the folder, run: gradle build
3. The mod is build/libs/veltrix-client-2.0.0.jar
(Or upload the folder to GitHub, including .github, and download the jar from the Actions tab.)

INSTALL
1. Install Fabric Loader for 1.21.4 (fabricmc.net).
2. Put veltrix-client-2.0.0.jar and Fabric API for 1.21.4 in your .minecraft/mods folder.

KEYS (change in Options > Controls)
R  Kill Aura   (own world, LAN host or server op)
Y  Auto Hit    (own world, LAN host or server op)
H  Auto Sprint
G  Fly         (double-tap jump)
N  No Fall
B  Full Bright

COMMAND
/range 1-6     Kill Aura range in blocks (default 4)

Use movement modules only where the server rules allow them.

MENU
Right Shift opens and closes the menu (change it under Settings).
Settings are saved to config/myclient.json.

POJAVLAUNCHER (Android)
1. Create a Fabric 1.21.4 profile.
2. Put veltrix-client-2.0.0.jar and Fabric API 1.21.4 in that profile's mods folder.
3. Edit your touch controls, add a button and assign it to Right Shift.

SERVERS THAT ALLOW CHEATS
An admin can allow Veltrix for everyone on the server with these two commands:
/scoreboard objectives add veltrix_allowed dummy
/scoreboard objectives setdisplay list veltrix_allowed
To turn it off again: /scoreboard objectives remove veltrix_allowed
