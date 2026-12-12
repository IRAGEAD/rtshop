#!/usr/bin/env python3
"""4.9.5 「다시 쓴 연대기」 (사용자 12-12 14:22 「이미 1장을 진행한 사람들이 나중에 니코나 힐데 등이 나올 때 혼동하지 않도록 요약이나 설명 등으로 변경된 스토리를 알려 주면」):
장마다 다시 쓴 줄거리 (주인공 · 니코 · 힐데 중심 — 예전 판으로 지나온 사람이 놓친 장면) 와 만난 사람 카드의 글. 한국어 · 영어를 lang 파일에 합친다.
python3 tools/gen_recap.py src/main/resources/assets/rtshop/lang
곶의 이야기 (종장 6막) 는 4.9.0 에서 새로 생겨 예전 판이 없으므로 넣지 않는다 (예전 판으로 종장을 끝낸 사람은 지금 이어서 할 수 있음).
"""
import json
import sys

PARTS = {
    "c1": ("서장 · 1장 「잿불의 서약」", "Prologue · Chapter 1: The Embers' Oath",
           "폭풍의 눈이 배를 한 바퀴 돌던 날, 너는 같은 배를 탄 두 사람과 함께 베스탈리아에 내렸다. 바다 건너 소금 곶 고아원에서 함께 자란 친구 니코, 그리고 조사대 수석 힐데. "
           "네 목에는 어디 것인지 모르는 나무 패 (낚싯바늘과 물결 무늬) 가 걸려 있었고, 니코는 원장 바바라의 편지를 가져와 읽어 주곤 했다.\n\n"
           "힐데는 유적과 피라미드에 늘 한 걸음 먼저 가 있었다. 지옥의 요새에 혼자 들어갔다가 검은 해골에게 베여 갇혔을 때, 네가 해독제를 지어 데리고 나왔다.\n\n"
           "검은 별을 잠재운 뒤, 그 빛이 스친 니코를 마을 사람들이 하나둘 잊어 갔다. 너는 이사벨과 함께 니코의 참된 기억을 골라 재의 잉크로 그 이름을 다시 적었다. "
           "그 무렵부터 밤이면 숙소 창밖에 시든 사람이 서서, 가사 없는 가락을 흥얼거렸다.",
           "On the day the eye of the storm circled your ship, you came ashore at Vestalia with two others from the same boat: Nico, the friend who grew up with you at the Salt Cape orphanage across the sea, "
           "and Hilde, top of the survey corps class. Around your neck hung a wooden token carved with a fishhook and waves, from nowhere you knew, and Nico would bring Matron Barbara's letters and read them to you.\n\n"
           "Hilde was always one step ahead at the ruins and the pyramid. When she went into the Nether fortress alone and was cut down by black skeletons, you brewed the antidote and brought her out.\n\n"
           "After you laid the Black Star to rest, the town began to forget Nico, whom its light had brushed. With Isabel you chose his true memories and wrote his name again in ash ink. "
           "From then on, a withered figure would sometimes stand outside your window at night, humming a tune without words."),
    "c2": ("2장 「녹슨 맹세」", "Chapter 2: The Rusted Vow",
           "로란이 스무 해 전 잃은 원정대의 명패를 찾아 나서자, 니코는 로란 곁에서 인원을 같이 세며 따라다녔다 — 나갈 때 한 번, 돌아와서 한 번. "
           "나선의 심연이 보여 준 원정대의 기억 속에서, 너에게만 창밖의 그 가락이 들렸다.\n\n"
           "힐데는 사원에서 카엘의 낙서를 먼저 베끼다가 「할아버지도 이 길을 걸었대. 수도회 전령이었거든.」 한마디만 남기고 떠났다. "
           "카엘의 편지 귀퉁이에 붙은 작은 기사 봉인을 알아본 것도 힐데뿐이었다.\n\n"
           "설원에 들기 전 모닥불에는 로란 · 이사벨 · 니코 · 힐데가 둘러앉았다. 눈보라 속에서 로란을 데리러 혼자 올라간 니코와 로란을, 네가 불을 들고 찾아 데려왔다. "
           "첫 굴 앞 모닥불에서 니코는 열두 번째 자리에 앉았고, 로란은 처음으로 인원을 한 번만 셌다.",
           "When Roran set out to recover the name tags of the expedition he lost twenty years ago, Nico tagged along and counted heads beside him: once going out, once coming back. "
           "In the expedition's memory the Spiral Abyss showed you, only you heard that tune from the window.\n\n"
           "Hilde was copying Kael's scrawls at the temple before you and left with a single line: \"My grandfather walked this road too. He was an Order messenger.\" "
           "She was also the only one who recognized the little knight's seal on the corner of Kael's letter.\n\n"
           "Before the snowfields, Roran, Isabel, Nico and Hilde sat around one campfire. When Nico climbed alone into the blizzard to fetch Roran, you carried fire up and brought them both back. "
           "At the campfire before the first cave, Nico took the twelfth seat, and for the first time Roran counted only once."),
    "c3": ("3장 「얼어붙은 바다의 항해일지」", "Chapter 3: The Log of the Frozen Sea",
           "어부 오스카는 얼음 낚시 자리에서 네 나무 패를 보고 「어부 집 표시 같군. 어디 거요?」 하고 물었다. 그 옆에서 니코는 미끼를 먹었다. "
           "언 당번들이 지키는 전초기지에는 힐데가 먼저 와 있었고, 「이런 걸 본 적 있어. 그림으로.」라고만 했다.\n\n"
           "「아버지」를 부르는 목소리를 따라 얼음 미로로 혼자 들어간 오스카를 네가 찾아 데리고 나왔다. 배들의 무덤에서 니코는 뱃머리를 두 번 세어, 아무도 세지 않던 스무 번째 배를 찾았다.\n\n"
           "부두의 장례 맨 뒷줄에는 힐데가 서 있었다. 저울의 섬에서는 말 탄 기사와 날개 봉인이 새겨진 죄목 돌판을 먼저 보고, 말없이 뒤집어 놓았다. "
           "장이 끝날 무렵 원장의 넷째 편지가 왔다 — 네가 실려 온 작은 배 둘레를 폭풍이 한 바퀴 돌고 갔다고. 건네주듯이.",
           "At the ice-fishing hole, Oscar the fisher saw your wooden token and asked, \"Looks like a fisher family's mark. Where's it from?\" Nico ate the bait beside him. "
           "At the outpost of frozen watchmen, Hilde had arrived first and only said, \"I've seen this before. In a picture.\"\n\n"
           "When Oscar followed a voice calling \"Father\" alone into the ice maze, you found him and led him out. At the graveyard of ships, Nico counted the prows twice and found the twentieth ship no one had counted.\n\n"
           "Hilde stood in the back row at the funeral on the docks. On the island of the Scales she saw a charge stone carved with a mounted knight and a winged seal before anyone else, and silently turned it face down. "
           "Near the chapter's end came the matron's fourth letter: the storm had gone once round the little boat you arrived in, as if handing you over."),
    "c4": ("4장 「일곱 봉인」", "Chapter 4: The Seven Seals",
           "코넬리아의 지도에는 봉인이 아닌 작은 표시가 하나 있었다 — 곶 하나와 작은 만, 「작은 배 하나. 폭풍의 눈 속.」 "
           "힐데는 기사단 명부를 들고 와, 장로가 말한 먼 지부 같은 것은 없다고 했다.\n\n"
           "힐데가 1장의 흔적 유적에서부터 모아 온 도기 조각으로 항아리를 맞추자, 니코가 그 표시를 알아보았다 — 네 나무 패와 같은 낚싯바늘과 물결, 「곶 끝 집」. "
           "바다 밑 사제의 노래를 받을 때, 너는 처음 듣는 노래의 다음 음을 알았다.\n\n"
           "저울의 섬에서 힐데는 뒤집어 두었던 돌판을 바로 놓고 소리 내어 읽었다. 문 없이 수호자를 깨운 죄. 깨운 손은 수도회 전령 기사 지크문트 — 힐데의 할아버지. 그 둘레는 곶의 마을. "
           "장로가 건넨 「이름 없는 명단」의 끝에는 갓난아이 하나가 적혀 있었고, 장갑을 벗은 장로는 곶에 간 편지도 자기가 썼다고 털어놓았다.",
           "Cornelia's map held one small mark that was not a seal: a cape and a little bay, \"One small boat. In the eye of the storm.\" "
           "Hilde brought the knights' roster and said the distant branch the elder spoke of had never existed.\n\n"
           "When Hilde pieced together a jar from the shards she had gathered ever since the first ruins, Nico recognized its mark: the same fishhook and waves as your token, \"the house at the end of the cape.\" "
           "Taking up the sea priests' song, you knew the next note of a song you had never heard.\n\n"
           "On the island of the Scales, Hilde set the stone right and read it aloud. The crime of waking a guardian without a gate. The hand that woke it: Order messenger knight Siegmund, her grandfather. Around it: the village on the cape. "
           "The nameless roll the elder handed you ended with one infant, and when he took off his glove, the elder admitted he had written the letter to the cape as well."),
    "c5": ("종장 「연대기의 마지막 장」", "Finale: The Last Chapter of the Chronicle",
           "장로의 빈 방, 천 년 치 일기에는 스무 해 전 곶의 일이 두 장 더 있었다 — 끝 집의 여자가 갓난아이를 작은 배에 실어 폭풍 쪽으로 밀었고, 폭풍이 그 배를 감쌌다. 「적지 않는다.」\n\n"
           "다시 켠 등불 아래로, 기록고 계단에만 앉아 있던 힐데가 처음으로 들어왔다. 이름을 적는 장면 끝에는 빈 줄 하나가 남았다 — 「곶 끝 집 · (　　)」.\n\n"
           "사라진 이사벨을 찾아 원정대가 나설 때 니코는 로란 곁에서 같이 셌다. 「나갈 때 한 번.」 무너지는 불꽃 경기장에서 손바닥을 덴 이사벨을 네가 데리고 나오자, 문 앞에서 세던 니코가 말했다. 「…하나 더.」\n\n"
           "종장을 이미 끝냈다면, 곶의 이야기 (「곶」부터) 는 지금 이어서 할 수 있다.",
           "In the elder's empty room, his thousand years of diaries held two more pages about the cape twenty years ago: a woman at the end house set a baby in a small boat and pushed it toward the storm, and the storm wrapped around the boat. \"I will not write it down.\"\n\n"
           "Under the relit lantern, Hilde, who had only ever sat on the archive steps, came inside for the first time. The naming ended with one blank line: \"The end house of the cape · (     )\".\n\n"
           "When the expedition set out to find the missing Isabel, Nico counted beside Roran: \"Once going out.\" When you carried Isabel, her palm burned, out of the collapsing arena of flame, Nico, counting at the gate, said: \"…One more.\"\n\n"
           "If you have already finished the finale, the cape's story (from \"The Cape\") is open to you now."),
}

PEOPLE = {
    "nico": ("니코", "Nico", "친구 · 소금 곶 고아원에서 함께 자람", "Friend · grew up with you at the Salt Cape orphanage",
             "잘 웃고 많이 먹고, 지도를 거꾸로 본다. 네가 조사대에 지원하자 따라서 지원했다. 로란 곁에서 인원을 같이 센다.",
             "Laughs a lot, eats a lot and reads maps upside down. Joined the survey corps because you did. Counts heads beside Roran."),
    "hilde": ("힐데", "Hilde", "라이벌 · 같은 배의 조사대 수석", "Rival · top of the survey corps class on your ship",
              "말이 짧고 늘 한 걸음 앞서 있다. 몰락한 기사 집안 — 할아버지가 옛 수도회 기사였다는 것만 말한다.",
              "Short with words and always a step ahead. From a fallen knightly house; says only that her grandfather was a knight of the old Order."),
    "siegmund": ("지크문트", "Siegmund", "힐데의 할아버지 · 수도회 전령 기사", "Hilde's grandfather · Order messenger knight",
                 "문 없이 수호자를 깨워, 곶의 마을이 지워지게 한 손.",
                 "The hand that woke a guardian without a gate, and so erased the village on the cape."),
}

UI = {
    "rtshop.recap.title": ("다시 쓴 연대기", "The Chronicle, Rewritten"),
    "rtshop.recap.sub_old": ("이야기가 새로 쓰였습니다 — 예전 판으로 지나온 장의 바뀐 줄거리", "The story has been rewritten: what changed in the chapters you played before"),
    "rtshop.recap.sub": ("지금까지의 연대기 — 지나온 장만 열립니다", "The story so far: only the chapters you have passed are open"),
    "rtshop.recap.close": ("닫기", "Close"),
    "rtshop.recap.short.c1": ("서장 · 1장", "Prologue · Ch. 1"),
    "rtshop.recap.short.c2": ("2장", "Chapter 2"),
    "rtshop.recap.short.c3": ("3장", "Chapter 3"),
    "rtshop.recap.short.c4": ("4장", "Chapter 4"),
    "rtshop.recap.short.c5": ("종장", "Finale"),
    "rtshop.recap.people": ("만난 사람", "People you met"),
    "rtshop.recap.no_people": ("이 장에서 새로 만난 사람은 없습니다.", "No one new in this chapter."),
    "rtshop.recap.locked": ("아직 지나지 않은 장입니다. 이 장을 끝내면 줄거리가 열립니다.", "You have not passed this chapter yet. Finish it to open its story."),
    "rtshop.recap.progress": ("진행 중인 장입니다. 이 장을 끝내면 줄거리가 열립니다.", "You are in this chapter. Finish it to open its story."),
    "rtshop.recap.state.0": ("아직", "Not yet"),
    "rtshop.recap.state.1": ("진행 중", "In progress"),
    "rtshop.recap.state.2": ("지나옴", "Passed"),
    "rtshop.recap.state.3": ("다시 씀 · 예전 판으로 지나옴", "Rewritten · you played the old version"),
    "rtshop.recap.note_old": ("예전 판으로 진행한 기록은 그대로 이어집니다. 앞으로 대화와 동행에 이 사람들이 나옵니다.",
                              "Your progress from the old version carries on as it was. From now on these people appear in talks and journeys."),
    "rtshop.recap.reopen": ("다시 보기: /rtshop recap", "Open again: /rtshop recap"),
    "rtshop.recap.notice": ("[연대기] 이야기가 새로 쓰였습니다. 예전 판으로 지나온 장의 바뀐 줄거리를 「다시 쓴 연대기」에서 볼 수 있습니다.",
                            "[Chronicle] The story has been rewritten. See what changed in the chapters you played before in \"The Chronicle, Rewritten\"."),
    "rtshop.recap.open_link": ("[열기]", "[Open]"),
    "rtshop.recap.sent": ("%s 에게 「다시 쓴 연대기」를 열었습니다.", "Opened \"The Chronicle, Rewritten\" for %s."),
}


def entries():
    out = dict(UI)
    for k, (tko, ten, xko, xen) in PARTS.items():
        out["rtshop.recap.part." + k] = (tko, ten)
        out["rtshop.recap.text." + k] = (xko, xen)
    for k, (nko, nen, rko, ren, xko, xen) in PEOPLE.items():
        out["rtshop.recap.person." + k + ".name"] = (nko, nen)
        out["rtshop.recap.person." + k + ".role"] = (rko, ren)
        out["rtshop.recap.person." + k + ".text"] = (xko, xen)
    return out


def main():
    out = sys.argv[1]
    ko = json.load(open(out + '/ko_kr.json', encoding='utf-8'))
    en = json.load(open(out + '/en_us.json', encoding='utf-8'))
    for k, (a, b) in entries().items():
        ko[k] = a
        en[k] = b
    json.dump(ko, open(out + '/ko_kr.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    json.dump(en, open(out + '/en_us.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
    print('recap keys', len(entries()), 'ko', len(ko), 'en', len(en))


if __name__ == '__main__':
    main()
