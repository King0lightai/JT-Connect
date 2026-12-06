"""Turns the saved JobTread Connect schedule page into a conference pack JSON.

    curl -sL https://www.jobtread.com/connect/schedule -o schedule.html
    python3 tools/scrape_jobtread_schedule.py schedule.html app/src/main/assets/conference.json

Needs beautifulsoup4. Venue/info fields at the bottom are hand-written; update them for a new year.
"""
import json, re, sys
from datetime import datetime
from bs4 import BeautifulSoup, Tag

html = open(sys.argv[1], encoding="utf-8").read()
s = BeautifulSoup(html, "html.parser")

order = {}
for i, el in enumerate(s.descendants):
    if isinstance(el, Tag):
        order[id(el)] = i
pos = lambda el: order[id(el)]

def clean(t):
    return re.sub(r"[ \t]+", " ", t.replace("\xa0", " ")).strip()

def text_block(el):
    # Keep paragraph breaks between child blocks.
    parts = [clean(x) for x in el.get_text("\n").split("\n")]
    out, prev = [], None
    for p in parts:
        if p:
            out.append(p)
    return "\n".join(out)

days = []
for el in s.find_all(string=re.compile(r"^\s*[A-Z][a-z]{2} \d{1,2}, \d{4}\s*$")):
    d = datetime.strptime(el.strip(), "%b %d, %Y").date().isoformat()
    days.append((pos(el.parent), d))
days.sort()

def day_at(p):
    cur = days[0][1]
    for dp, d in days:
        if dp <= p:
            cur = d
    return cur

def parse_time(label):
    label = clean(label).upper()
    m = re.match(r"(\d{1,2})(?::(\d\d))?\s*(AM|PM)?\s*-\s*(\d{1,2})(?::(\d\d))?\s*(AM|PM)", label)
    if not m:
        return None, None
    sh, sm, sap, eh, em, eap = m.groups()
    def mins(h, mm, ap):
        h = int(h) % 12 + (12 if ap == "PM" else 0)
        return h * 60 + int(mm or 0)
    end = mins(eh, em, eap)
    start = mins(sh, sm, sap or eap)
    if sap is None and start > end:
        start -= 12 * 60
    f = lambda x: f"{x // 60:02d}:{x % 60:02d}"
    return f(start), f(end)

tracks = {}
def read_tags(container):
    out = []
    for a in container.select('a[href*="sessions?tags="]'):
        tid = a["href"].split("tags=")[1]
        tip = a.find_previous_sibling("div", attrs={"role": "tooltip"})
        tracks.setdefault(tid, {"id": tid, "name": clean(a.get_text()), "description": clean(tip.get_text()) if tip else ""})
        if tid not in out:
            out.append(tid)
    return out

def read_location(container):
    a = container.select_one("a.glightbox")
    if not a:
        return None, None
    return clean(a.get_text()), "https://www.jobtread.com" + a["href"] if a["href"].startswith("/") else a["href"]

def read_speakers(container):
    out = []
    for d in container.select("div.italic"):
        line = clean(d.get_text())
        if not line or d.find_parent("button") or "Description" in line and "," not in line:
            continue
        name, _, role = line.partition(",")
        out.append({"name": name.strip(), "role": role.strip()})
    return out

def read_description(container, sid):
    p = container.find(id=f"accordion-panel-{sid}") or container.select_one('[id^="accordion-panel-"]')
    return text_block(p) if p else ""

sessions = []
seen = set()
# Every time block: a sticky time label plus a body.
for label in s.select("div.sticky.bg-blue-500"):
    block = label.find_parent("div", class_="md:flex")
    if block is None:
        continue
    start, end = parse_time(label.get_text())
    day = day_at(pos(label))
    h2 = block.find("h2")
    kind = clean(h2.get_text()) if h2 else ""
    subs = [d for d in block.select("div.is-filterable[id][data-tags]") if d.select_one("div.font-connect")]
    if subs:
        for d in subs:
            sid = d["id"]
            if sid in seen:
                continue
            seen.add(sid)
            title = clean(d.select_one("div.font-connect").get_text())
            loc, mapurl = read_location(d)
            sessions.append({
                "id": sid, "day": day, "start": start, "end": end, "block": kind,
                "title": title, "location": loc, "mapUrl": mapurl,
                "tracks": read_tags(d), "speakers": read_speakers(d),
                "description": read_description(d, sid),
            })
    else:
        holder = block.select_one("div[id][data-tags]")
        sid = holder["id"] if holder else re.sub(r"\W+", "-", kind.lower())
        if sid in seen:
            continue
        seen.add(sid)
        tags = ",".join(x.get("data-tags") or "" for x in [holder, block.parent] if x is not None)
        loc, mapurl = read_location(block)
        # Category label shown above some general items ("Breakfast & Lunch", "Check-in").
        sessions.append({
            "id": sid, "day": day, "start": start, "end": end,
            "block": "Keynote" if "keynote" in tags else "General",
            "title": kind, "location": loc, "mapUrl": mapurl,
            "tracks": [], "speakers": read_speakers(block),
            "description": read_description(block, sid),
        })

sessions.append({
    "id": "womens-summit", "day": days[0][1], "start": "09:00", "end": "16:00", "block": "General",
    "title": "JobTread Women's Summit", "location": None, "mapUrl": None, "tracks": [], "speakers": [],
    "description": "Join fellow women in construction for a full day of connecting, learning, and leading together. Additional ticket required.",
})
for x in sessions:
    if x["description"].lower().startswith("description coming soon"):
        x["description"] = ""

pack = {
    "format": 1,
    "id": "jobtread-connect-2027",
    "name": "JobTread Connect 2027",
    "shortName": "Connect 2027",
    "organizer": "JobTread",
    "location": "Addison, TX (Dallas)",
    "venue": "Renaissance Dallas Addison Hotel",
    "address": "15201 Dallas Pkwy, Addison, TX 75001",
    "timezone": "America/Chicago",
    "startDate": days[0][1],
    "endDate": days[-1][1],
    "website": "https://www.jobtread.com/connect",
    "scheduleUrl": "https://www.jobtread.com/connect/schedule",
    "source": "Public schedule at jobtread.com/connect/schedule, retrieved " + datetime.now().date().isoformat(),
    "info": [
        {"title": "Plan your trip", "body": "Tue Jan 12: fly in, arrive by 3 PM for early check-in.\nWed Jan 13: Day 1 + Welcome Party.\nThu Jan 14: Day 2 + Big Night Out.\nFri Jan 15: Day 3 ends at 4 PM. Fly out after 6 PM."},
        {"title": "Conference hotel", "body": "Renaissance Dallas Addison Hotel\n15201 Dallas Pkwy, Addison, TX 75001\nHotel parking is $10/day. Check-in 3 PM, check-out 11 AM."},
        {"title": "Airports", "body": "Dallas Love Field (DAL): 12 miles, about 24 min.\nDFW International (DFW): 20 miles, about 25 min by car, or DART Silver Line to Addison Station, then a short walk."},
        {"title": "NARI CEU credit", "body": "Education sessions and keynotes are approved for NARI Continuing Education Units. Mark sessions as attended in this app, then export your attendance list from the CEU screen and submit it to NARI."},
    ],
    "tracks": sorted(tracks.values(), key=lambda t: t["name"]),
    "sessions": sorted(sessions, key=lambda x: (x["day"], x["start"] or "", x["title"])),
}
json.dump(pack, open(sys.argv[2], "w", encoding="utf-8"), ensure_ascii=False, indent=1)
print(len(sessions), "sessions;", len(tracks), "tracks;", [d for _, d in days])
