# Changelog

## 0.3.0-beta.1

这一版把空间站、防护服、地牢、星图和新界面一次放齐，还有从空间站跳下去的玩法。

- **去空间站：** 带上折叠空间站，在星图里选地球轨道或月球轨道。飞过去、对接、离开、回家，全程没有加载界面。
- **从空间站掉下去，会落回它绕着的那颗星球：**
  - 背着再入伞包：趴在隔热盾上穿过大气，出了云层扔掉盾，小伞把主伞拉出来，平安落地。
  - 没有伞包，穿着隔焰服：全身烧得通红，拖着火尾撞进地面，留下一个坑。
  - 两样都没有：在半空烧成灰。东西不会烧掉，落在下面的地面上，聊天栏会写坐标。
  - 在月球上空：宇航服会自动喷气刹车，没穿宇航服就会摔死。
  - 掉到一半退出游戏，回来会接着掉。落点在你的火箭上次停过的地方附近。
- **防护服：** 月面服能扛住月球的夜晚。外面可以再套一件外壳：舱外工作服喷气更有力，突击服挡攻击，暗影服自带灯，隔焰服不怕火。应急服折起来只占一格，撑三分钟。都在宇航服工作台做。
- **真正的地牢：** 废弃月面基地的地下多了一层一层的通道，机械蟹王住在最里面的洞里，要先找到门禁卡。蟹王的贴图按原版的 16×16 重画。
- **星图：** 坐进火箭按 M，恒星、行星和卫星都能放大，去不了的地方会写还差什么。
- **界面换成原版的样子：** 宇航装备并进 E 键背包，不再单独占一个键。屏幕上的字都改短了，详细说明放在鼠标提示和航行日志里。
- **第一次踏上月球** 有一段专门的镜头，一动就会跳过。

要注意：地牢只出现在还没有去过的月面，旧存档请走远一些，或者开新存档。地牢里的机关和三种坠落结局都在两种显卡接口上自动跑过，真实显卡上的帧数、声音和多人还没有试过。

怎么装：Minecraft 26.4.1、Fabric Loader 0.20.1 或更新、对应版本的 Fabric API，把这个 jar 放进 mods 文件夹。

---

Stations, suits, a dungeon, the star map and new screens, all in one build, and a way down from a station without a ship.

- **To a station:** carry a folded station and choose Earth orbit or Moon orbit on the star map. The flight there, docking, leaving and the way home have no loading screen.
- **Whoever falls off a station comes down on the body below it:**
  - With a re-entry pack: face down on a heat shield through the air, the shield goes below the clouds, a small chute pulls out the large one, and you land safely.
  - Without it but in a flame shell: glowing red, with a trail of fire, into the ground. It leaves a crater.
  - With neither: burnt to ashes on the way. Your things do not burn. They lie on the ground below, and the chat says where.
  - Above the Moon: the jets of a space suit brake by themselves. Without a suit the ground is the end.
  - Leave the game halfway down and it goes on when you come back. You land near the place where your rocket last stood.
- **Suits:** the lunar suit keeps warm through the Moon's night. One shell goes over it: stronger jets, armour, a lamp, or one that fire does not get through. An emergency suit folds into one slot and lasts three minutes. All are made at the suit bench.
- **A real dungeon:** halls under the abandoned base on the Moon, and the Lunar Mech-Crab King in a cave at their end, behind a gate that needs a card. Its textures are redrawn at the game's own 16×16.
- **The star map:** sit in a rocket and press M. Look at stars, planets and moons up close. Where you cannot go yet, it says what is missing.
- **Screens in the game's own style:** space gear is part of the inventory on E and no longer needs a key. The words on the screen are short, and the details are in tooltips and the Voyage Log.
- **The first step on the Moon** has a scene of its own. Move, and it ends.

Please note: the dungeon only appears where nobody has been on the Moon yet, so walk further in an old save or start a new one. All of this ran by itself on both graphics backends. Frame rates on real graphics cards, sound and multiplayer have not been tried.

To install: Minecraft 26.4.1, Fabric Loader 0.20.1 or newer and the Fabric API for it, and this jar in the mods folder.

## 0.2.1-beta.1

修试玩里发现的问题，外加一个改动：火箭举过头顶。

- **升空时看到的就是你自己的世界：** 火箭飞高以后，脚下的地面按你这个存档的真实地形画，哪里是河、哪里是森林都对得上。超平坦世界就是一片平地，不会再冒出河流。从月球回来时也一样。
- **月面虚影没了：** 站在月面或飞得不高时，远处只有平原接着延伸到地平线，不会再看到一层假的环形山。升到两百多格以上，远处的地形才从地平线慢慢出现，而且是真实的环形山位置。
- **Boss 血条不再跟着人走：** 离开月球、死亡、退出重进或走远以后，血条都会消失。
- **火箭要用双手举起来：** 拿着火箭时，整枚火箭横着举过头顶，走路会跟着晃，第一人称能看到自己的两只手托着船身，别的玩家看到的也一样。

已经知道、下一版才做的：机械蟹王现在还在地面上，它会搬进真正的地牢。界面会改成原版风格，宇航装备并进 E 键背包。从空间站掉下去会回到对应的星球。星图会进游戏。

怎么装：Minecraft 26.4.1、Fabric Loader 0.20.1 或更新、对应版本的 Fabric API，把这个 jar 放进 mods 文件夹。

---

Fixes for what was found while playing, and one change: a rocket is lifted over the head.

- **What you see from the climb is your own world:** high up, the ground below is drawn from the real land of this save, with its rivers and woods where they are. A superflat world is a flat plain, and no river appears in it any more. The same goes for the way back from the Moon.
- **No more ghost of a surface on the Moon:** from the ground or a low height only the plain goes on to the horizon. Above two hundred blocks or so the far land comes up from the horizon, with the craters where they really are.
- **A boss's bar no longer follows you:** it goes when you leave the Moon, die, log out or walk away.
- **A rocket takes both arms:** whoever holds one lifts the whole ship over their head, lying across. It rocks with every step, you see both of your hands under the hull, and others see the same.

Known, and coming next: the Lunar Mech-Crab King still stands on the surface and will move into a real dungeon. The screens will take on the game's own look, with the space gear inside the inventory on E. Falling off a station will lead back to the body it orbits. The star map will come into the game.

To install: Minecraft 26.4.1, Fabric Loader 0.20.1 or newer and the Fabric API for it, and this jar in the mods folder.

## 0.2.0-beta.1

按新标准重做的测试版：飞行、声音、月面和模型都重新做过。

- **飞行重做：** 从点火到登月是一条真实的弧线，火箭的船头一直跟着航向转，不再平移。先绕地球，再点火离开，半路掉头，用引擎刹车，绕月后弯着落下去。回程单独做，不是倒放，最后竖着落回自己的发射台。第一次飞是完整版，以后自动变短。
- **火箭声音全部自己合成：** 低鸣、咆哮、爆裂、气流分层播放。离得越远到得越晚，冲出大气后声音慢慢消失，舱内能听见船身在抖。
- **月球会留下痕迹：** 走过的地方有脚印，不会自己消失。火箭落地会吹开月尘，留下吹痕和四个脚垫的印子。月尘按抛物线落下，不像烟。
- **下船不再卡在着陆腿里。** 着陆时只在真的缺东西时才弹出清单。
- **24 件实物改成立体模型：** 火箭、氧气瓶、零件、宇航服、遗物，在手里、格子里、地上和展示框里都是立体的。
- **贴图重画：** 月面地块有多种花纹和碎石，火箭有编号、喷口、管线和磨损，发射台的九块板会拼成一整块，机器有使用过的痕迹。
- **航行日志：** 按 J 打开。七号一步一步告诉你下一步做什么、材料去哪找。
- **月球上的废弃基地和机械蟹王：** 第一次放进测试版。有的房间有空气，开错门会被气流卷出去。打蟹王要等它跳的时候引它掉进裂开的地面，打完三件遗物里挑一件。
- 机器按放进去的材料选最合适的配方。

还没有的：星图正在做，这一版在座舱里用左右移动键选目的地。轨道空间站只能在创造模式里试，还没有专门测过。机器、生物和界面的声音还有一部分借用原版。

怎么装：Minecraft 26.4.1、Fabric Loader 0.20.1 或更新、对应版本的 Fabric API，把这个 jar 放进 mods 文件夹。建议开新存档。旧存档没有专门测过，月面地形改过，新旧地块交界处会有断层。

---

A test build made again to a new standard: the flight, the sound, the Moon's ground and the models are all new.

- **The flight, made again:** one true arc from ignition to the Moon, with the nose always turning along the way, so the ship no longer slides. Around Earth, away, turning round halfway, braking with the engine, around the Moon and down in a curve. The way home is its own flight and not the same film backwards, and ends upright on your own launch pad. The first flight is the long one, later ones are shorter.
- **Every rocket sound is our own:** rumble, roar, crackle and jet in layers. It reaches you later from further away, fades as the air gets thin, and in the cabin you hear the hull shake.
- **The Moon keeps marks:** footprints stay where you walked. A landing blows the dust away and leaves a scorched ring and the prints of four feet. Dust falls in arcs, not like smoke.
- **You no longer get out inside the landing legs.** The list before getting out only shows when something is missing.
- **24 things are solid models now:** the rocket, oxygen tanks, parts, suit and relics, in the hand, in slots, on the ground and in frames.
- **New textures:** several patterns and loose stones for the Moon's ground, a rocket with number, jets, pipes and wear, nine plates that join into one launch pad, and machines that look used.
- **Voyage Log:** press J. Number Seven tells you step by step what comes next and where things are found.
- **The abandoned base and the Lunar Mech-Crab King on the Moon** are in a test build for the first time. Some rooms have air, and the wrong door carries you out with the wind. Lure the king onto cracked ground when it jumps, and choose one relic of three afterwards.
- Machines pick the recipe that fits best what is in them.

Not there yet: the star map is being made. In this build you choose where to go with the keys for left and right in the cabin. Stations in orbit can only be tried in creative mode and were not tested on purpose. Some sounds of machines, creatures and screens are still borrowed from the game.

To install: Minecraft 26.4.1, Fabric Loader 0.20.1 or newer and the Fabric API for it, and this jar in the mods folder. A new world is best. Old worlds were not tested on purpose, and the Moon's ground has changed, so there will be steps where old and new chunks meet.

## 0.1.0-beta.3

月球有了主人，轨道上能安家，还有人给你带路。

- **航行日志：** 按 J 打开。七号一步一步告诉你下一步做什么、材料去哪找，做到了会送东西。右上角能切换「跟着走、只给提示、自由探索」。
- **废弃基地：** 在月面平坦的地方。有的房间有空气，有的没有，开错门会被气流卷出去。
- **月球机械蟹王：** 守在基地北边的院子里。它的壳打不动，它要跳的时候站到裂开的地面上，再躲开。
- **三件遗物挑一件：** 磁力靴、折跃喷气、静电手套。一起打的人每人都有一份。
- **空间站：** 用装配吊臂做折叠空间站，带着上船，在座舱里按左右移动键选目的地。地球和月球的轨道上各能建一座，站里没有重量。
- 机器按放进去的材料选最合适的配方。

---

The Moon has an owner now, there is room for a home in orbit, and somebody shows you the way.

- **Voyage Log:** press J. Number Seven tells you step by step what comes next and where things are found, and sends you something for each step. At the top right you choose between being guided, being told only what you did, and exploring by yourself.
- **The abandoned base:** on level ground on the Moon. Some rooms have air, others do not, and the wrong door carries you out with the wind.
- **The Lunar Mech-Crab King:** keeps watch in the yard north of the base. Nothing gets through its shell. Stand on cracked ground when it is about to jump, then step aside.
- **One relic of three:** magnetic boots, a blink thruster or static gloves. Everybody who fought gets their own.
- **Stations:** make a folded station at the gantry, take it on board and choose where to go with the keys for left and right. There is one orbit around Earth and one around the Moon, and nothing has weight inside.
- Machines pick the recipe that fits best what is in them.

## 0.1.0-beta.2

第一个试玩版：在生存模式里从零开始，造机器、造火箭、飞去月球采矿，再活着回来。一个人就能玩完。

怎么装：Minecraft 26.4.1、Fabric Loader 0.20.1 或更新、对应版本的 Fabric API，把这个 jar 放进 mods 文件夹。

怎么走到月球：
1. **挖矿：** 铝土矿在高度 64 附近最多，锡石在 52 附近，方铅矿在地下 4 附近。石英砂在水底，原油在地面的黑色油坑里。
2. **第一批机器：** 先做手摇压板机，把铝锭压成铝板。然后做燃煤发电机、铝电线、电动压板机、电炉和电路制造机。
3. **小火箭：** 露天铺 3×3 发射台，放上送星火箭。它会带着飞行数据落回来，化学引擎要用到。
4. **大火箭：** 把吊臂贴着发射台放。它先做零件，零件齐了就把火箭一段一段吊起来装好。
5. **燃料：** 炼油厂把原油变成火箭燃料，加油机放在发射台旁边。
6. **氧气和宇航服：** 集氧机放在树下，充氧机给氧气瓶充气，宇航服工作台做轨道服。按 U 打开宇航服栏。
7. **出发：** 右键上船，看一眼出发清单，按住空格点火。

月球上有什么：
- 右下角的数字告诉你还能待多久。氧气会用完，影子里和坑底很冷。
- 月尘兔趴在月尘里，走近才弹起来，喂胡萝卜能驯养。玻璃蟹会横着绕到你背后。空壳宇航员还在巡逻，打破它的氧气罐会乱飞。
- 钛铁矿、永影坑里的水冰、含氦月壤、稀土岩，还有熔岩管。
- 用密封机和气闸搭一间有空气的房子，就能摘头盔和睡觉。
- 水冰能化成水，再变成氧气和回程的燃料。
- 回不来的时候，用求救信标叫一艘船来。

还没有的：废弃基地、首领、空间站、任务日志和剧情。

---

The first build to really play: start with nothing in survival, build the machines and the rocket, fly to the Moon, mine there and come home alive. One person can do all of it.

To install: Minecraft 26.4.1, Fabric Loader 0.20.1 or newer and the matching Fabric API, with this jar in the mods folder.

The way to the Moon:
1. **Mining:** bauxite is most common around height 64, cassiterite around 52, galena around 4. Silica sand lies under water, crude oil in black pools on the surface.
2. **First machines:** a hand press turns aluminum ingots into plates. Then a coal generator, aluminum wire, an electric press, an electric furnace and a circuit fabricator.
3. **The small rocket:** lay a 3 by 3 launch pad under open sky and set the satellite carrier on it. It comes back with flight data, which the chemical engine needs.
4. **The large rocket:** put the assembly gantry right beside the pad. It makes the parts, then its crane puts the rocket together piece by piece.
5. **Fuel:** the refinery turns crude oil into rocket fuel, and the fuel pump stands beside the pad.
6. **Oxygen and a suit:** the oxygen collector works under trees, the compressor fills bottles, the suit workbench makes the orbital suit. U opens the suit window.
7. **Leaving:** right-click to get in, look at the checklist, hold Space to ignite.

On the Moon:
- The number at the lower right tells how long you can stay. Oxygen runs out, and shadows and pits are cold.
- Moondust hares lie in the dust and leap when you come near; carrots tame them. Glass crabs go around you sideways. Hollow suits are still on patrol, and fly about when their tank is hit.
- Ilmenite, ice in pits that never see the Sun, regolith with helium, rare earth rock, and lava tubes.
- A room with an oxygen sealer and an airlock has air: take off the helmet and sleep there.
- Ice becomes water, then oxygen and fuel for the way home.
- If you cannot get back, a rescue beacon calls a ship.

Not in it yet: the abandoned base, the boss, stations, the logbook and the story.

## 0.1.0-beta.1

第一个试飞版：从地球飞到月球，再飞回来。只有飞行，还没有生存玩法。

怎么试：
1. 装 Minecraft 26.4.1、Fabric Loader 0.20.1 或更新、对应版本的 Fabric API，把这个 jar 放进 mods 文件夹。
2. 用创造模式开一个世界（创造模式会自动加满燃料），打开「星际工业」物品栏。
3. 露天铺一块 3×3 的发射台，把一阶火箭放上去，右键上船，按住空格点火。
4. F5 换视角，M 切换航线图，巡航时按住空格快进。落月后按 Shift 下船；回来时再上船，按住空格。

已经有的：真实距离的地球、月球、太阳和星空；换世界没有加载画面；中途退出，回来接着飞；月球地形和低重力；座舱、仪表和低配电脑用的航线图。

还没有的：合成配方、燃料、氧气、机器、矿物和生物。声音先借用原版的。

---

The first build to try: fly from Earth to the Moon and back. It holds the flight only, no survival gameplay yet.

How to try it:
1. Install Minecraft 26.4.1, Fabric Loader 0.20.1 or newer and the matching Fabric API, and put this jar into the mods folder.
2. Open a creative world (creative mode fills the tank by itself) and the "Stellar Industries" tab.
3. Lay a 3 by 3 launch pad under open sky, set the Tier 1 Rocket on it, right-click to get in and hold Space to ignite.
4. F5 changes the view, M toggles the route map, holding Space fast-forwards the cruise. On the Moon, Shift lets you out; to fly home, get in and hold Space again.

In it: Earth, the Moon, the Sun and the stars at real distances; no loading screen between worlds; leave the game on the way and go on where you stopped; Moon terrain and low gravity; a cabin, instruments and a route map for weak computers.

Not in it yet: recipes, fuel, oxygen, machines, ores and creatures. Sounds are borrowed from the game for now.
