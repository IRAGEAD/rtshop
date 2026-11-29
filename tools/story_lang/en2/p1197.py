# 3.90 (P-7 · P-8): 지금과 다른 옛 내용을 걷어 낸 대사 · 안내서 · 초보 / 직업 퀘스트 글 (source2.json 1197 ~ 1250, 같은 순서)
START = 1197
EN = [
    # 1197-1205 대사 (장비 상인 · 잡화 상인 · 레이드 상인 · 출석 상점 · 식당 · 순위 기록원 · 시청 서기)
    "Good gear only comes out for those who have walked that far. That's the rule.",
    "If you want to buy metal, bring me a stack of it first. Gear you'll have to forge once with your own hands. After that I'll sell you as much as you like.",
    "Knocked down by a guardian? I have Retry Tickets! Use one within ten minutes of falling and you're right back there. Not cheap, mind you!",
    "I'm Sera, the Raid Merchant. I sell the entry tickets for the weekly raid.",
    "I'm Ellie, I keep the attendance shop. I sell the restore ticket that brings back a broken streak.",
    "Miss a day and the first time is forgiven. If it breaks after that, come find a restore ticket. It has to be used within a day.",
    "Bring me a dish a cook has made and I'll pay a little extra. A good dish belongs on the menu!",
    "Where an Ember Stone stands, the top five names rise on the rock. Names the fire remembers, they say. Same numbers as my ledger.",
    "Ms. Ellie keeps the attendance shop. Buy the restore ticket for a broken streak there.",
    # 1206 기억의 문
    "Story bosses do not stand somewhere in the world. You fight them in a room set apart, beyond the Memory Gate.\n\n"
    "· You must be on the quest that asks you to defeat that boss.\n"
    "· Opening it: in the quest journal (/rtshop quest) or in an NPC's quest talk, pick that quest and press the 'Memory Gate · Boss fight' button. A gate opens three or four blocks ahead of you (a ring of ash on the ground and a doorframe of firelight).\n"
    "· Going in: walk into the gate. Party members within 16 blocks of the one who opened it cross over together. After that, until the boss wakes, party members can still walk into the gate to join.\n"
    "· The gate closes after a minute if nobody goes in. Press the button to open it again.\n"
    "· Inside, the boss is still asleep. When you are ready, right-click the ember in the middle. If nobody touches it, the boss wakes by itself after a while (the time left is shown at the bottom of the screen).\n"
    "· When it falls, its drops go to your bag and you return to where the gate stood.\n"
    "· You do not lose Gold if you fall inside. Open the gate again to retry. If your party is still fighting, a Boss Retry Ticket puts you back into that fight. (See 'Boss Retry Ticket'.)\n"
    "· The more of you go in, the stronger the boss. (See 'Parties'.)\n"
    "· Return tickets cannot be used inside.\n\n"
    "Some opponents are met without the Memory Gate. For those, go to the structure the quest names.",
    # 1207 화면 표시
    "Type /rtshop hud to drag the Gold, quest and PvP displays with the mouse.\n\n"
    "· Click a display to select it, then change its size, font and text size.\n"
    "· Tab selects the next display and the arrow keys nudge it.\n"
    "· Each display can be switched on or off.\n"
    "· The party display's style and place are changed in the party window (P by default), not here.\n"
    "· 'Language' switches the text of the displays, and 'Story language' the text of dialogue, quests and this guidebook, between Korean and English (by default they follow the game language).",
    # 1208 쓰러졌을 때
    "When you fall you lose part of the Gold in your wallet. Money kept in the bank is not lost.\n\n"
    "· Gold checks you carry lose value at the same rate.\n"
    "· When you rise again, Revival Sickness stays with you for 5 minutes: max health −30% and move speed −20%. Milk does not cure it.\n"
    "· A Revival Remedy from the General Merchant cures the sickness at once.\n"
    "· If you fall fighting a story boss, you lose no Gold and get no sickness. Within 10 minutes a Boss Retry Ticket can take you back to that boss.\n"
    "· Without a bed or respawn anchor, you rise again at the town's home point.\n\n"
    "Leave large sums in the bank before you set out.",
    # 1209-1211 보스 재도전권
    "Boss Retry Ticket",
    "Sold at the general store (15,000 G by default). Hold it and right-click within 10 minutes of falling to a story boss, and you return to that boss's ground.\n\n"
    "· When you fall, a notice tells you a Retry Ticket can take you back. With no such record, or after 10 minutes, it cannot be used and no ticket is spent.\n"
    "· A Memory Gate boss: if your party is still fighting, you rejoin that fight.\n"
    "· If the Memory Gate fight is already over (also when you fell fighting alone), a new gate opens without spending the ticket. It is the same as the quest's 'Memory Gate · Boss fight' button.\n"
    "· A boss standing in the world: you go to a safe spot near where you fell. For a moment after returning you take less damage.",
    "retry boss try again retry ticket death",
    # 1212-1214 성 이동권과 귀가권
    "Castle Pass and Home Ticket",
    "Tickets that shorten the long walks inside town. Sold at the general store (5,000 G each by default). They work only inside the town walls: hold one and keep right-click pressed to travel.\n\n"
    "· Castle Pass: takes you to the castle. Used near the castle, it brings you back to the fountain square.\n"
    "· Home Ticket: takes you home. That is your bed, then your land, then the fountain square, whichever exists first.\n"
    "· After one use, wait 10 minutes for the next, and you can buy up to 10 a day.\n"
    "· They cannot be used in raid zones or behind the Memory Gate.",
    "castle pass home ticket house castle teleport travel",
    # 1215 명령어
    "· /rtshop quest : quest journal\n"
    "· /rtshop hud : move the on-screen displays\n"
    "· /rtshop balance : see wallet and savings\n"
    "· /rtshop check <amount> : write a Gold check\n"
    "· /rtshop land : my land settings\n"
    "· /rtshop job : see my jobs\n"
    "· /party : the party window (the P key opens it too: create, invite, leave) · /party info : list the members\n"
    "· /pc <text> : party chat\n"
    "· /pvp : turn PvP on or off\n"
    "· /bounty : see the bounties I took\n"
    "· /rtshop notebook : the field notebook (if you lost yours)\n"
    "· /rtshop stocks : guild share prices\n"
    "· /rtshop mapmark resend : receive all map marks again\n"
    "· /fpscheck : type it where the game gets slow; it measures for 30 seconds and leaves a record file in the game folder (send that file when looking for the cause)\n"
    "· /bgm : background music (\"Welcome to Oakhaven\" by day, \"Whispers of the Elderwood\" by night). /bgm off · /bgm on · /bgm 0-100 for the volume. The \"Background Music (RT)\" slider in the game's Music & Sounds settings works too\n"
    "· Reports (bugs, suggestions, player reports, land or trade trouble): talk to Haru the Town Clerk and choose 'File a report'. Your reports and their answers are in that window, or /rtshop report list\n"
    "· A boss entrance can be skipped with Enter (change the key under 'Skip scene' in Controls)",
    # 1216 마을 상점
    "Each merchant handles different goods. Switch between buying and selling at the top of the window.\n\n"
    "· Mod weapons, armor, tools and trinkets cannot be crafted. Get them from shops or the gacha.\n"
    "· The exception is the gear the Equipment Merchant wants you to craft and deliver (Epic Fight's base weapons, magic staffs and wands): that can be crafted. (See 'Equipment Merchant Deliveries'.)\n"
    "· Staffs are sold by the Equipment Merchant. Ink, spell books and scrolls are bought from Elise the Archmage: talk to her and choose [Browse the magic shop].\n"
    "· Things that only bosses drop are not in any shop. You must win them yourself.\n"
    "· Things you pulled from the gacha cannot be sold to shops (dismantle them into shards instead).\n"
    "· Weapons, armor, shields, bows, staves and trinkets cost more to buy the stronger they are. What a shop pays for them stays the same, so selling one back brings far less than you paid.",
    # 1217 장비 상인 납품
    "Some of the minerals and gear the Equipment Merchant sells can only be bought after you deliver them first. Each player counts separately.\n\n"
    "· Minerals and enhancement materials (coal, iron, gold, diamond and so on): sell 64 of that item (16 for netherite) to the Equipment Merchant, and from then on you can buy it.\n"
    "· Gear (vanilla weapons, armor, tools, bows and shields, Epic Fight's base weapons, and the magic staffs of the RPG Series and Iron's Spells): once you have crafted it yourself, sell one to the Equipment Merchant and you can buy it. Gear that can't be crafted (tridents, chainmail armor and the like) opens by selling one you found.\n"
    "· This gear can be crafted at a crafting table even when it comes from a mod. Look up how in the recipe viewer (JEI).\n"
    "· Items that count as a delivery pay only 25% of the usual price. Once it's complete, selling pays as usual.\n"
    "· In the shop window a locked item shows how many you have sold so far (for example 12/64), or 'Craft' or 'Deliver'. Hover over it for details.",
    # 1218 식당
    "Only cooks can sell dishes to the restaurant owner, who pays a little more than the food merchant.\n\n"
    "· Dishes and drinks are bought at the restaurant only. The food merchant buys dishes but does not sell them.\n"
    "· Basic food such as bread and cooked meat is on the menu from the start.\n"
    "· Other dishes, and the cook's potions, go on the menu once a cook has sold one, and anyone can buy what is on the menu.\n"
    "· The extra (+5%) is paid only for hand-cooked dishes. Food crafted straight at a table or simply baked in a furnace fetches the same as at the food merchant.",
    # 1219-1221 카지노 칩
    "Casino Chips",
    "Only Casino Chips can be bet in the casino games. Things like ores, ingots and gems cannot.\n\n"
    "· The Ticket Seller sells chips for 1,000 G.\n"
    "· Cash in leftover chips for 900 G under [Sell] at the Ticket Seller or the casino exchange (a 10% fee).",
    "casino chip roulette bet exchange",
    # 1222 농사
    "Only seeds bought from the crop merchant can be planted. Harvesting a crop gives no seeds.\n\n"
    "· For crops that are their own seed, like carrots and potatoes, buy the separate 'planting only' item.\n"
    "· Right-click a fully grown crop to harvest it. If the same seed is in your bag, it is replanted for you.\n"
    "· A better hoe harvests a wide area at once (crouch for a single block).\n"
    "· Crops you grew and harvested yourself get a star grade, and more stars sell for more.\n"
    "· Starting the farmer's job quests gives you one empty starter field in town for free (once per player). If you didn't get it, press [Get a starter field] in the land merchant's window.",
    # 1223 직업과 무기
    "A combat job raises or lowers damage and attack speed by weapon type. You are strong with your own kind of weapon and clumsy with others.\n\n"
    "· A weapon's description names its type (sword, axe, spear, bow, staff…).\n"
    "· Anyone can use magic. But unless you are a mage, spell power drops to 60% and cast time and cooldowns become 1.3 times as long (default values).\n"
    "· A spell cast without a staff in hand has 60% power for everyone. Hold a staff for full power.\n"
    "· Without a combat job there are no such bonuses or penalties.",
    # 1224 장비 강화
    "There is only one enhance anvil in town. Right-click it and place your gear in the left slot; the panel beside it shows the odds, materials and Gold. Take the gear out of the right slot to enhance it.\n\n"
    "· The result is one of success (+1), no change, damage (-1) or destruction. It gets harder as the level rises.\n"
    "· Every failure (no change or damage) raises that item's next success chance a little (by 10% of that level's chance, up to 5 times). A success resets it.\n"
    "· Legendary and higher gear and hidden gear are never destroyed. The destruction share goes half to no change and half to damage.\n"
    "· How to use a guard: put it in the slot right next to the gear (the middle slot) and enhance. One is used on that attempt and is gone whatever the result. Only one kind can go in at a time, and right-clicking it in your hand does nothing.\n"
    "· Damage Guard: a damage result leaves the level as it is.\n"
    "· Destruction Guard: a destruction result keeps the item and turns into damage (-1).\n"
    "· Enhancement Protection: stops both damage and destruction, so the level stays as it is.\n"
    "· Guards are sold in the Equipment Merchant's Enhance tab. The bottom right of the panel shows the guard that is on.\n"
    "· Enhanced gear shows +N before its name and gains attack or defense. Bows, crossbows and guns raise the damage of their arrows and bullets, and staffs and wands raise spell damage, by the same share.\n"
    "· From +8, armour also cuts the damage you take (adding up over the pieces you wear, up to 40%), because armour points stop rising at 30.",
    # 1225 뽑기
    "Pull weapons, pets and trinkets from the luck merchant. Tickets are bought with Gold from the Ticket Seller ('Buy tickets' in the gacha window opens the same shop).\n\n"
    "· 'Odds table' shows the chance of every single item.\n"
    "· What you pull cannot be sold to shops. 'Dismantle' gives shards, and 'Tickets' trades saved-up shards for tickets.\n"
    "· Pets come as summon tickets. Right-click the ground and the pet appears already tamed.",
    # 1226-1227 룬 제단
    "There is only one rune altar, in town. With magic tickets you draw skill books there, and you reroll the enchantments of your gear.\n\n"
    "· The tickets (random, or chosen field) are sold by the Ticket Seller.\n"
    "· Touch a rune stone to choose a field (attack, defense, dodge, passive, movement); touch it again to go back to random. Touch the summoning sigil to draw.\n"
    "· Place gear on the altar and touch the blue sigil: all its enchantments are cleared and one new enchantment is put on.\n"
    "· The odds by grade are shown in the panel beside the altar. On a failure nothing comes out.",
    "magic rune enchant reroll skill book ticket",
    # 1228-1229 주간 순위
    "The ranking clerk ranks everyone by this week's record in each category.\n\n"
    "· When the week ends, the top three of each category get rewards. Collect them from the clerk. A place pays only when someone else is ranked below it (no reward for a place reached alone).\n"
    "· First place may show an 'of the Week' title for the next week.\n"
    "· Earnings and spending count only money made and spent at shops, quests and the like. Money passed between people is not counted.\n"
    "· Where an Ember Stone has been raised, this week's top five names rise on it, one category after another (every 10 seconds). Right-click the stone to open the rankings.",
    "ranking leaderboard weekly reward ember stone",
    # 1230 상점 토지
    "Player shop stands go on shop lots only. The shop lots are 9 market stalls: 7 on the square just inside the south-east gate, and 2 at the edge of a square a little way north of it.\n\n"
    "· Pick a stall on the map at the land merchant: [Lots] → [Shop lots]. The price is twice the land deed's price (by the stall's area).\n"
    "· One player can own several lots. You get the stall building as it stands: put your stands in it, or rebuild it as you like.\n"
    "· Rent has two parts: every week the base rent (15% of the price) is taken from your bank, then your wallet (the week you buy is free), and every sale on that lot's stands gives up 5% of the sale amount.\n"
    "· If the base rent cannot be paid it piles up and the stands on that lot close. It is paid automatically once you have the money, or pay it now at the land merchant or a stand.\n"
    "· Not needed any more? 'Give back land' in the land settings returns half the price (remove the stands first).",
    # 1231-1232 파티
    "Open the party window with the P key ('Party window' in Controls) or /party. A party holds up to 12.\n\n"
    "· The left panel shows each member's health, jobs and whereabouts. The leader uses the '⋯' beside a name to pass on the leadership or remove a member.\n"
    "· The right panel lists the players online, nearest first. Press [Invite] to call one, and accept or decline an invitation you received there too.\n"
    "· The party display on screen comes in three styles (nameplate, slim, medallion); move it with [Move].\n"
    "· Outlines: party members are drawn with an outline, each in their own colour. It shows through walls and only on your own screen. You can turn it off in the party window.\n"
    "· Pings: tap the middle mouse button ('Ping' in Controls) to mark the spot you are looking at with 'Here'. Hold it and a wheel opens; move the mouse to choose Here, Danger, Help or Loot.\n"
    "· Aim at a monster, a chest or an ore and the mark sticks to that target. A ping shows on your party's screens for 8 seconds, and you can place two every 3 seconds.\n"
    "· Party members cannot hurt each other.\n"
    "· Members nearby share progress on mob-slaying quest goals.\n"
    "· For bosses, only those who personally dealt a set share of the health are credited with the kill.\n"
    "· Bosses grow stronger the more of you fight: from the second fighter on, each one adds +50% health and +5% attack (default values; alone, nothing changes). Behind the Memory Gate it is the number inside when the boss wakes; for a boss in the world, the party members nearby (64 blocks) at the first hit. Raid bosses follow the raid's own settings.\n"
    "· /pc <text>, or [Party chat] in the party window, talks to party members only.",
    "party invite leader ping outline party window HUD boss fighters",
    # 1233 PvP
    "No one can PvP inside town. Outside town, only those who both have PvP on can hurt each other.\n\n"
    "· Turn it on and off with /pvp. It can be turned on only where PvP is allowed.\n"
    "· Right after hitting or being hit you cannot turn it off for a moment.\n"
    "· The PvP display on screen shows your state and what kind of place you are in.\n"
    "· Someone else's pet can be hit only when both the attacker and its owner have PvP on. Even then it does not die: it is downed for a while and gets up again (60 seconds by default).",
    # 1234 WOM
    "High-end weapons for Epic Fight. The Equipment Merchant sells them, at a very high price.\n\n"
    "Each has its own combo and special skill, so be sure to open its weapon manual.",
    # 1235-1236 Iron's Spells
    "Magic cast from spells inscribed in a spell book. Anyone can use it, but unless you are a mage it is weaker and slower to cast (see 'Jobs and weapons').\n\n"
    "· Casting costs mana. Mana refills over time.\n"
    "· Talk to Elise the Archmage and choose [Browse the magic shop] to buy ink, spell books and scrolls. Anyone can buy ink; spell books and scrolls are for mages only.\n"
    "· Monsters that cast spells drop a scroll now and then.\n"
    "· Staffs: craft one yourself and deliver it to the Equipment Merchant, and from then on you can buy it. (See 'Equipment Merchant Deliveries'.)",
    "spell mana ink scroll spell book magic shop Elise",
    # 1237 RPG 시리즈
    "Staves and spell books of the RPG Series, such as Wizards and Paladins.\n\n"
    "· Put a spell book in the spell book slot, then hold a staff, choose a spell and cast it.\n"
    "· No runes are needed. Each cast uses Iron's Spells mana. Without mana nothing is cast.\n"
    "· Staffs and wands: craft one yourself and deliver it to the Equipment Merchant, and from then on you can buy it. (See 'Equipment Merchant Deliveries'.)",
    # 1238 보스와 전리품
    "Things only bosses drop cannot be bought or sold in shops. You win them yourself.\n\n"
    "· Hover over something a boss dropped and that boss's story is attached.\n"
    "· Story bosses are fought inside a 'Memory Gate.' Falling in there costs no Gold.\n"
    "· The more of you fight, the stronger the boss (see 'Parties'). When you fall, a Boss Retry Ticket can take you back.\n"
    "· The Codex records the stats and drops of bosses you have beaten.",
    # 1239-1240 초보 퀘스트 「첫 사냥」
    "Monsters come out at night. First, stop by the Equipment Merchant and say hello. I'll mark where the merchant is on the quest notice in the corner of your screen and on your map. The Equipment Merchant only sells gear after you have crafted one yourself and delivered it, so make your first weapon with your own hands. Then defeat 5 monsters and come back. Don't push yourself. There's no shame in running when it's dangerous.",
    "Stop by the Equipment Merchant, then defeat 5 monsters. Any kind will do.",
    # 1241-1250 직업 선행 퀘스트 (장비 상인은 직접 만들어 납품한 장비부터 판다)
    "A swordsman must be able to provide his own blade. Go to the Equipment Merchant and buy a sword. He only sells a sword after you have crafted one yourself and delivered it. Wooden or stone, make one and hand it over first, then buy. Don't pick a dull edge just because it's cheap.\n"
    "[epicfight] Iron tachi too: craft one yourself and deliver it, and from then on the Equipment Merchant sells it. Longswords, greatswords, spears: each weapon uses different skills, so try holding all sorts.",
    "Buy a sword from the Equipment Merchant (craft the same sword yourself and deliver one, and you can buy it).\n"
    "[epicfight] Iron tachi too: craft one yourself and deliver it, and from then on the Equipment Merchant sells it. Longswords, greatswords, spears: each weapon uses different skills, so try holding all sorts.",
    "A warrior needs a heavy axe! Go to the Equipment Merchant and buy one. He only sells an axe after you've made one yourself and handed it over! Carve a wooden one if you must! The heavier it feels, the better!\n"
    "[rogues] An iron double axe you can buy from the Equipment Merchant right away, no delivery needed. A hefty weapon that suits a warrior perfectly!",
    "Buy an axe from the Equipment Merchant (craft the same axe yourself and deliver one, and you can buy it).\n"
    "[rogues] An iron double axe you can buy from the Equipment Merchant right away, no delivery needed. A hefty weapon that suits a warrior perfectly!",
    "A guardian starts with a shield. Buy a shield from the Equipment Merchant. He sells shields once you have crafted one yourself and delivered it.\n"
    "[paladins] Iron kite shields the Equipment Merchant sells right away, no delivery needed. A heavy shield used by paladins.",
    "Buy a shield from the Equipment Merchant (craft a shield yourself and deliver one, and you can buy it).\n"
    "[paladins] Iron kite shields the Equipment Merchant sells right away, no delivery needed. A heavy shield used by paladins.",
    "For an archer, the bow is part of your body. Buy a bow and 16 arrows from the Equipment Merchant. He sells bows once you've crafted one yourself and delivered it. Arrows he just sells.\n"
    "[archers] Composite longbows the Equipment Merchant sells right away, no delivery needed. It takes time to draw fully, but it flies that much farther and harder.",
    "Buy a bow and 16 arrows from the Equipment Merchant (craft a bow yourself and deliver one, and you can buy it).\n"
    "[archers] Composite longbows the Equipment Merchant sells right away, no delivery needed. It takes time to draw fully, but it flies that much farther and harder.",
    "This time, bring down 5 monsters with spells, dear. Anything you kill with a blade or a bow doesn't count.\n"
    "[wizards] A novice wand: craft one yourself and deliver it to the Equipment Merchant, and from then on you can buy it, dear. Make a spell book at the spell binding table and fill it with spells, then hold a wand or staff to use them.",
    "Defeat 5 monsters with spells.\n"
    "[wizards] A novice wand: craft one yourself and deliver it to the Equipment Merchant, and from then on you can buy it, dear. Make a spell book at the spell binding table and fill it with spells, then hold a wand or staff to use them.",
]
