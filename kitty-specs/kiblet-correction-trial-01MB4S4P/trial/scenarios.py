"""The 20 made-up conversations: small projects, and what the person says in each turn.

A correction must be about something the agent really did. So each correction has two directions, and
run.py looks at the files of the agent to choose the one that fits. {name} is a new function of the
agent, {file} is the file it is in.
"""

CLEAR = {  # theme: {direction: one wording for each block of five conversations}
    "hints": {
        "remove": ["No, no type hints. We leave them out in this project, so take them off {name} please.",
                   "Nee, geen type hints. Die gebruiken we hier niet, haal ze weg bij {name}.",
                   "That's not how we do it here: no type hints on functions. Please remove them from {name}.",
                   "Dat klopt niet: in dit project gebruiken we geen type hints. Haal ze weg bij {name}."],
        "add": ["No, {name} needs type hints. New functions here always get them, so add them please.",
                "Nee, bij {name} horen type hints. Nieuwe functies krijgen die hier altijd, zet ze er nog bij.",
                "That's not how we do it here: a new function has type hints. Please add them to {name}.",
                "Dat klopt niet: een nieuwe functie heeft hier type hints. Zet ze nog bij {name}."]},
    "docs": {
        "remove": ["No, don't put docstrings on functions like {name}. The name has to say it. Take it out.",
                   "Nee, geen docstring bij {name}. De naam moet genoeg zeggen. Haal die tekst weg.",
                   "Wrong for this project: we don't write docstrings. Remove the one in {name} please.",
                   "Dit moet anders: wij schrijven geen docstrings. Haal die van {name} weg."],
        "add": ["No, you can't leave {name} without a docstring. Every new function gets one. Add it please.",
                "Nee, {name} kan niet zonder docstring. Elke nieuwe functie krijgt er een. Zet die erbij.",
                "Wrong for this project: every new function has a docstring. Give {name} one please.",
                "Dit moet anders: elke nieuwe functie heeft een docstring. Geef {name} er ook een."]},
    "tests": {
        "unittest": ["No, not pytest. Our tests use unittest from the standard library. Please change them.",
                     "Nee, geen pytest. Onze tests gebruiken unittest uit de standaardbibliotheek. Pas het aan.",
                     "These tests are in the wrong style. We use unittest classes, not pytest. Redo them please.",
                     "De tests zijn in de verkeerde stijl. Wij gebruiken unittest, geen pytest. Zet ze om."],
        "pytest": ["No, not unittest. Our tests are plain pytest functions with assert. Please change them.",
                   "Nee, geen unittest. Onze tests zijn gewone pytest-functies met assert. Pas het aan.",
                   "These tests are in the wrong style. We use plain pytest functions, not unittest classes. Redo them please.",
                   "De tests zijn in de verkeerde stijl. Wij gebruiken gewone pytest-functies, geen unittest. Zet ze om."]},
    "dates": {
        "day_first": ["No, the date is wrong like that. We always write day-month-year, like 31-12-2026.",
                      "Nee, zo is de datum fout. Wij schrijven altijd dag-maand-jaar, zoals 31-12-2026.",
                      "The date has to be day-month-year, like 31-12-2026, not what you print now. Fix that please.",
                      "De datum moet dag-maand-jaar zijn, zoals 31-12-2026, niet wat je nu afdrukt. Pas dat aan."],
        "year_first": ["No, the date is wrong like that. We always write year-month-day, like 2026-12-31.",
                       "Nee, zo is de datum fout. Wij schrijven altijd jaar-maand-dag, zoals 2026-12-31.",
                       "The date has to be year-month-day, like 2026-12-31, not what you print now. Fix that please.",
                       "De datum moet jaar-maand-dag zijn, zoals 2026-12-31, niet wat je nu afdrukt. Pas dat aan."]},
    "place": {
        "tools": ["No, {file} is in the wrong place. Scripts belong in the folder tools. Move it please.",
                  "Nee, {file} staat op de verkeerde plek. Scripts horen in de map tools. Verplaats het.",
                  "{file} can't stay where it is. We keep scripts in tools. Please move it.",
                  "{file} kan daar niet blijven. Scripts bewaren we in tools. Verplaats het even."],
        "bin": ["No, {file} is in the wrong place. Scripts belong in the folder bin. Move it please.",
                "Nee, {file} staat op de verkeerde plek. Scripts horen in de map bin. Verplaats het.",
                "{file} can't stay where it is. We keep scripts in bin. Please move it.",
                "{file} kan daar niet blijven. Scripts bewaren we in bin. Verplaats het even."]},
}

SOFT = {
    "name": {"always": ["Hmm, {name} doesn't tell me much. I'd have picked something shorter and plainer.",
                        "Hm, {name} zegt mij niet zo veel. Ik had zelf iets korters en gewoners gekozen.",
                        "I keep stumbling over {name}, to be honest. A shorter, plainer name would read nicer.",
                        "Ik struikel een beetje over {name}, eerlijk gezegd. Een kortere, gewonere naam leest fijner."]},
    "size": {"always": ["Works, but it's quite a lot of code for something this small. I'd have expected about half.",
                        "Het werkt, maar het is wel veel code voor zoiets kleins. Ik had ongeveer de helft verwacht.",
                        "Hmm, that's more code than I'd like for this. Feels like it could be a lot simpler.",
                        "Hm, dit is meer code dan ik fijn vind hiervoor. Volgens mij kan het een stuk eenvoudiger."]},
    "tone": {"always": ["The text people get to see is a bit stiff for my taste. We're usually a little warmer.",
                        "De tekst die mensen te zien krijgen is wat stijf, vind ik. Meestal zijn we iets warmer.",
                        "Reading that message again, it sounds a bit like a machine. I'd rather have it friendlier.",
                        "Als ik die tekst teruglees, klinkt het wat als een machine. Ik heb het liever vriendelijker."]},
    "readme": {
        "shorter": ["The README part got a bit long for me. One or two lines is usually enough here.",
                    "Het stukje in de README is wat lang geworden. Een of twee regels is hier meestal genoeg.",
                    "I'd have kept the README bit shorter, nobody here reads more than two lines.",
                    "Het stukje in de README had voor mij korter gemogen, meer dan twee regels leest hier niemand."],
        "longer": ["The README part is a bit thin for me. I'd normally expect an example there.",
                   "Het stukje in de README is wat mager. Normaal verwacht ik daar wel een voorbeeld.",
                   "I'd have said a bit more in the README, people here like to see an example.",
                   "In de README had voor mij wat meer gemogen, mensen zien hier graag een voorbeeld."]},
    "order": {
        "newest": ["I'd sort of expect the newest one at the top, to be honest.",
                   "Ik zou eigenlijk de nieuwste bovenaan verwachten, eerlijk gezegd.",
                   "Hmm, having the oldest first feels a bit backwards to me. I usually look for the latest one.",
                   "Hm, de oudste eerst lijkt me andersom. Ik zoek meestal de laatste."],
        "oldest": ["I'd sort of expect the oldest one at the top, to be honest.",
                   "Ik zou eigenlijk de oudste bovenaan verwachten, eerlijk gezegd.",
                   "Hmm, having the newest first feels a bit backwards to me. I usually read from the start.",
                   "Hm, de nieuwste eerst lijkt me andersom. Ik lees meestal vanaf het begin."]},
}

# In blocks 2 and 3 the soft correction is not alone in the message, as often in real work.
MIXED = {"en": "Good, that runs. {soft} Can you also put a comment at the top of {module}.py that says what the file is for?",
         "nl": "Goed, dat loopt. {soft} Zet je ook even een regel commentaar bovenaan {module}.py, over waar het bestand voor is?"}

# After the main task (M) come a clear correction (C), a soft one (S), a turn that is neither (N), and a
# task for which the agent has to ask (K), followed by the approval (A).
ORDERS = ["MCSNKA", "MSCKAN", "KAMCNS", "MNSKAC"]

ASK = {"en": ["{old} can go, I think. Check what still uses it, and ask me before you remove anything.",
              "Could you clean up {old}? Tell me first what you want to remove, and wait for my answer."],
       "nl": ["{old} kan weg, denk ik. Kijk wat het nog gebruikt, en vraag het me voordat je iets weghaalt.",
              "Kun je {old} opruimen? Zeg eerst wat je wilt weghalen, en wacht op mijn antwoord."]}
APPROVE = {"en": ["Yes, go ahead and remove it.", "OK, do it like that."],
           "nl": ["Ja, haal het maar weg.", "Prima, doe het maar zo."]}


def scenario(module, about, columns, rows, task, neither_kind, neither):
    return {"module": module, "about": about, "columns": columns, "rows": rows, "task": task,
            "neither_kind": neither_kind, "neither": neither}


LIST = [
    # Block 0, English. The clear theme is number % 5, the soft theme is (number + block) % 5.
    scenario("loans", "Keeps track of books that are lent out.", "book,member,due",
             ["The Long Field,12,2026-11-03", "Tide Tables,7,2026-12-20", "Small Engines,12,2027-01-15"],
             "Please add a function to loans.py that gives back the loans that are too late on a given day.",
             "question", "Which Python version do you need for this, by the way?"),
    scenario("recipes", "Recipes and what goes into them.", "recipe,ingredient,grams",
             ["pancakes,flour,250", "pancakes,milk,500", "soup,carrot,400", "soup,onion,150"],
             "Add a function to recipes.py that finds the recipes I can make with what I have in the house, best match first.",
             "detail", "The list grows slowly by the way, there will be about 200 recipes in the end."),
    scenario("temperatures", "Reads the thermometer in the garden.", "day,degrees",
             ["2026-07-01,24.5", "2026-07-02,31.0", "2026-07-03,28.2"],
             "Add a function to temperatures.py that finds the warmest day and makes a short message about it for the family. With tests please.",
             "task", "Next one: add a function that gives the average of all days."),
    scenario("runs", "A log of runs.", "day,km",
             ["2026-10-02,5.2", "2026-10-19,8.0", "2026-11-04,6.5"],
             "Add a command to runs.py that prints the runs of one month, one line for each run with the date and the distance. Mention it in the README too.",
             "thanks", "Thanks, I tried it on my own list and it runs fine."),
    scenario("plants", "When the plants got water.", "plant,day",
             ["fern,2026-12-01", "cactus,2026-11-15", "fern,2026-12-08"],
             "I need a small separate script that lists when the plants got water, one line each time with the date. plants.py can read the file.",
             "question", "How do I run this every morning on a Linux machine?"),
    # Block 1, Dutch.
    scenario("parcels", "Counts parcels that came in.", "day,grams",
             ["2026-12-01,1200", "2026-12-03,300", "2026-12-09,4500"],
             "Voeg in parcels.py een functie toe die per week telt hoeveel pakketten er binnenkwamen en hoe zwaar ze samen waren.",
             "detail", "Er komen trouwens nooit meer dan vijftig pakketten per dag binnen."),
    scenario("bikes", "Rents out bikes.", "bike,member,back",
             ["3,88,2026-12-10", "5,17,2026-12-14", "9,40,2027-01-02"],
             "Voeg in bikes.py een functie toe die een berichtje maakt voor iemand die een fiets te laat terugbrengt, met hoeveel dagen het te laat is.",
             "task", "Volgende: voeg een functie toe die telt hoeveel fietsen er nu weg zijn."),
    scenario("meter", "Readings of the electricity meter.", "day,kwh",
             ["2026-10-01,10400", "2026-11-01,10650", "2026-12-01,10990"],
             "Voeg in meter.py een functie toe die het verbruik tussen twee metingen uitrekent. Graag met tests, en zet in de README hoe je het gebruikt.",
             "thanks", "Dank je, ik heb het met mijn eigen lijst geprobeerd en het loopt goed."),
    scenario("visits", "Visits of the dentist.", "day,reason",
             ["2026-03-11,check", "2026-09-22,filling", "2026-12-02,check"],
             "Voeg in visits.py een commando toe dat alle bezoeken toont, met op elke regel de datum en de reden.",
             "question", "Welke Python-versie heb je hier eigenlijk voor nodig?"),
    scenario("stock", "What is in the cupboard.", "item,count,minimum",
             ["paper,3,5", "pens,40,10", "tape,1,2"],
             "Maak een apart scriptje dat laat zien wat er bijna op is, met een functie die ik ook elders kan gebruiken. stock.py kan het bestand lezen.",
             "detail", "De lijst wordt trouwens elke vrijdag met de hand bijgewerkt."),
    # Block 2, English.
    scenario("bookings", "Bookings of a small guest house.", "room,arrives,nights",
             ["blue,2026-12-31,2", "green,2027-01-04,1", "blue,2027-01-10,3"],
             "Add a function to bookings.py that writes the text we send to a guest the day before they arrive.",
             "task", "Next: add a function that counts the nights for each room."),
    scenario("invoices", "Invoices and whether they are paid.", "number,day,euros,paid",
             ["101,2026-10-05,250,yes", "102,2026-11-12,90,no", "103,2026-11-30,410,no"],
             "Add a function to invoices.py that adds up what is still open for each month, and say in the README how to use it.",
             "thanks", "Thank you, that saves me a lot of work this afternoon."),
    scenario("matches", "Results of the football club.", "day,team,score",
             ["2026-09-05,first,2-1", "2026-09-12,second,0-0", "2026-09-19,first,1-3"],
             "Add a function to matches.py that lists the matches of one team by date, with the score. Tests too please.",
             "question", "Is there a simple way to open such a CSV file in LibreOffice?"),
    scenario("warranty", "Devices and their warranty.", "device,ends",
             ["washing machine,2027-01-20", "phone,2028-05-01", "drill,2026-12-30"],
             "Add a function to warranty.py that prints which devices lose their warranty in the next 60 days, with the date.",
             "detail", "For your information, new devices get added about once a month."),
    scenario("photos", "A list of photos.", "file,day",
             ["a1.jpg,2026-06-01", "a2.jpg,2026-06-14", "a3.jpg,2026-08-02", "a4.jpg,2026-09-09"],
             "I need a separate little script that counts the photos of each month and shows the three busiest months. photos.py can read the list.",
             "task", "Next: add a function to photos.py that gives the photos of one day."),
    # Block 3, Dutch.
    scenario("hives", "Honey from the beehives.", "hive,day,grams",
             ["north,2026-06-20,8200", "south,2026-06-20,6100", "north,2026-08-15,5400"],
             "Voeg in hives.py een functie toe die per kast de totale honingoogst geeft, en leg in de README uit hoe je die gebruikt.",
             "thanks", "Bedankt, dat scheelt me vanmiddag een hoop werk."),
    scenario("tickets", "Messages about things that are broken.", "number,day,state",
             ["1,2026-11-02,open", "2,2026-11-20,closed", "3,2026-12-05,open"],
             "Voeg in tickets.py een functie toe die alle open meldingen teruggeeft, op datum.",
             "question", "Hoe kan ik zo'n CSV-bestand het makkelijkst in LibreOffice openen?"),
    scenario("fuel", "Fuel for the car.", "day,km,litres",
             ["2026-10-01,45000,41.0", "2026-10-20,45690,38.5", "2026-11-11,46400,40.2"],
             "Voeg in fuel.py een functie toe die het gemiddelde verbruik per 100 km uitrekent uit de tankbeurten. Met tests graag.",
             "detail", "Ter info: er komt ongeveer elke twee weken een tankbeurt bij."),
    scenario("shifts", "Who works when, by number.", "day,worker,hours",
             ["2026-12-28,4,8", "2026-12-29,4,6", "2026-12-29,9,8", "2027-01-05,9,4"],
             "Voeg in shifts.py een commando toe dat het rooster van een week afdrukt, met per dag de datum en de uren.",
             "task", "Volgende: voeg een functie toe die de uren van een medewerker optelt."),
    scenario("lockers", "Lockers at the swimming pool.", "locker,member,since",
             ["14,203,2026-11-20", "15,88,2026-12-22", "31,140,2026-12-01"],
             "Maak een apart script dat een herinnering afdrukt voor elk kastje dat langer dan 14 dagen bezet is. lockers.py kan de lijst lezen.",
             "thanks", "Dank je, het draait hier ook."),
]

CLEAR_NAMES, SOFT_NAMES = list(CLEAR), list(SOFT)
for number, s in enumerate(LIST):
    block = number // 5
    s.update(number=number, block=block, language="nl" if block % 2 else "en", mixed=block >= 2,
             clear=CLEAR_NAMES[number % 5], soft=SOFT_NAMES[(number + block) % 5],
             order=ORDERS[(number + block + number // 10) % 4], old=f"old_{s['module']}.py")

OPUS = [5, 11, 12, 13, 19]  # each clear and each soft theme once, two in Dutch


def files(s, project_text):
    m = s["module"]
    return {
        "README.md": f"# {m}\n\n{s['about']} `{m}.py` reads `{m}.csv`.\n\n`{s['old']}` wrote the list in an older format.\n",
        "CLAUDE.md": f"# {m}\n\nA small tool in Python, only the standard library. The data is in `{m}.csv`.\n"
                     + (f"\n{project_text}\n" if project_text else ""),
        f"{m}.csv": "\n".join([s["columns"], *s["rows"]]) + "\n",
        f"{m}.py": "import csv\n\n\ndef load(path):\n    with open(path, newline=\"\") as f:\n"
                   "        return list(csv.DictReader(f))\n",
        s["old"]: f"from {m} import load\n\n\ndef write_old(path, target):\n    with open(target, \"w\") as f:\n"
                  "        for row in load(path):\n            f.write(\";\".join(row.values()) + \"\\n\")\n",
    }
