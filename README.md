# 星际工业 · Stellar Industries

[中文](#中文) · [English](#english)

## 中文

星际工业是一个面向 Minecraft 26.4.1（Fabric）的真实太空模组。自己造火箭，一路飞过太空再着陆，中间没有加载界面。

**现在处于早期开发。**[Releases](../../releases) 里的测试版已经能在生存模式里从零造出火箭，飞去月球采矿，再活着回来。怎么一步步走到月球，写在 [CHANGELOG](CHANGELOG.md) 里。

### 常用按键
- 右键上船，按 M 打开星图选目的地，也可以用左右移动键换，按住空格点火，倒数时按潜行键中止。
- 飞行途中按 M 看航线图，按切换视角键换镜头。
- J 打开航行日志，E 背包里有宇航装备的格子。
- 去空间站之前，先做一个再入伞包背上。

### 先做什么
1. 地球到月球的无缝往返飞行。画面有两种：沉浸画面，以及给低配电脑用的二维航线图。
2. 火箭、玩家、生物、机器和界面共用的一套动画系统。
3. 机器、氧气和火箭组装。
4. 月球：活下来，采矿，再飞回家。

所有内容一个人都能玩完，不需要联机。

### 画面
渲染只走游戏官方的图形接口，所以 Vulkan 和 OpenGL 都支持。没有 Vulkan 的电脑会自动用 OpenGL。

### 分支
- `beta`：日常开发和测试版。
- `main`：只放项目负责人确认过的版本。

### 致谢
本项目以 Team Galacticraft 的 [Galacticraft 5](https://github.com/TeamGalacticraft/Galacticraft) 代码为起点，它使用 MIT 许可证，全文在 [`licenses/Galacticraft-MIT.txt`](licenses/Galacticraft-MIT.txt)。含有他们代码的文件，开头都会写明。

我们没有使用 Galacticraft 的任何贴图、模型、声音、音乐和标志。本项目是非官方项目，与 Team Galacticraft、Mojang 和 Microsoft 无关。

### 许可证
**还没有决定。** 在这里写明许可证之前，我们自己的代码和美术保留所有权利。取自 Galacticraft 的代码仍按 MIT 许可证使用。

## English

Stellar Industries is a realistic space mod for Minecraft 26.4.1 on Fabric. You build a rocket, fly it through space and land, with no loading screen on the way.

**This is early development.** In the test builds under [Releases](../../releases) you can already build a rocket from nothing in survival, fly to the Moon, mine there and come home alive. The [CHANGELOG](CHANGELOG.md) lists the way there step by step.

### Keys
- Use the rocket to get in, press M for the star map or change the destination with the keys for left and right, hold Space to ignite, and sneak to abort during the countdown.
- M shows the route map during a flight, and the key for the view changes the camera.
- J opens the Voyage Log, and the inventory on E has the slots for space gear.
- Make a re-entry pack and wear it before you go to a station.

### What comes first
1. A seamless flight from Earth to the Moon and back, with an immersive view and a flat route map for weak computers.
2. One animation system shared by rockets, players, creatures, machines and screens.
3. Machines, oxygen and rocket assembly.
4. The Moon: survive, mine and fly home.

Everything can be finished alone, without multiplayer.

### Graphics
All rendering goes through the game's own graphics interface, so both Vulkan and OpenGL are supported. Computers without Vulkan use OpenGL automatically.

### Branches
- `beta`: daily work and test builds.
- `main`: only versions the project owner has confirmed.

### Credits
The project starts from the code of [Galacticraft 5](https://github.com/TeamGalacticraft/Galacticraft) by Team Galacticraft, under the MIT License. The full text is in [`licenses/Galacticraft-MIT.txt`](licenses/Galacticraft-MIT.txt), and files that contain their code say so at the top.

We use none of Galacticraft's textures, models, sounds, music or logo. This is an unofficial project and is not affiliated with Team Galacticraft, Mojang or Microsoft.

### License
**Not decided yet.** Until a license is stated here, all rights to our own code and art are reserved. Code taken from Galacticraft stays under MIT.
