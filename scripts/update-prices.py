#!/usr/bin/env python3
"""Turns the European Commission's Weekly Oil Bulletin into a small JSON with Polish pump prices.

The bulletin (average weekly consumer prices, taxes included) is a 4 MB spreadsheet, too much for a phone
to download every week. Only the standard library is used.

    update-prices.py OUTPUT.json [INPUT.xlsx]     # without INPUT the current file is downloaded
"""
import html
import json
import re
import sys
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
import zipfile
from datetime import date, timedelta
from io import BytesIO

SITE = "https://energy.ec.europa.eu"
PAGE = SITE + "/data-and-analysis/weekly-oil-bulletin_en"
NS = "{http://schemas.openxmlformats.org/spreadsheetml/2006/main}"
COLUMNS = {"PB95": "PL_price_with_tax_euro95", "ON": "PL_price_with_tax_diesel", "LPG": "PL_price_with_tax_LPG"}
RATE = "PL_exchange_rate"
WEEKS = 160


def get(url):
    request = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 (Fuel-Log price updater)"})
    with urllib.request.urlopen(request, timeout=120) as response:
        return response.read()


def download():
    page = get(PAGE).decode("utf-8")
    links = [html.unescape(link) for link in re.findall(r'href="([^"]+\.xlsx[^"]*)"', page)]
    history = [link for link in links if "history" in link.lower()]
    if len(history) != 1:
        sys.exit(f"expected one price history link, found {len(history)}")
    return get(urllib.parse.urljoin(SITE, history[0]))


def read_rows(book):
    strings = [
        "".join(t.text or "" for t in item.iter(NS + "t"))
        for item in ET.fromstring(book.read("xl/sharedStrings.xml"))
    ]
    # The first sheet is "Prices with taxes".
    for _, row in ET.iterparse(book.open("xl/worksheets/sheet1.xml")):
        if row.tag != NS + "row":
            continue
        cells = {}
        for cell in row:
            value = cell.find(NS + "v")
            if value is not None and value.text is not None:
                column = re.match("[A-Z]+", cell.attrib["r"])[0]
                cells[column] = strings[int(value.text)] if cell.attrib.get("t") == "s" else value.text
        yield cells
        row.clear()


def number(text):
    try:
        return float(text)
    except (TypeError, ValueError):
        return None


def convert(data):
    rows = read_rows(zipfile.ZipFile(BytesIO(data)))
    by_name = {name: column for column, name in next(rows).items()}
    missing = [name for name in [RATE, *COLUMNS.values()] if name not in by_name]
    if missing:
        sys.exit(f"columns not found: {missing}")

    weeks = []
    for row in rows:
        serial, rate = number(row.get("A")), number(row.get(by_name[RATE]))
        if not serial or not rate:
            continue
        # Euro per 1000 l; the rate is given as euro for one zloty.
        zloty = rate if rate > 1 else 1 / rate
        week = {"date": (date(1899, 12, 30) + timedelta(days=int(serial))).isoformat()}
        for fuel, name in COLUMNS.items():
            price = number(row.get(by_name[name]))
            if price:
                week[fuel] = round(price * zloty / 1000, 3)
        weeks.append(week)
    weeks = sorted(weeks, key=lambda week: week["date"])[-WEEKS:]
    check(weeks)
    return weeks


def check(weeks):
    """Better no update than a wrong one: the app keeps the last good file."""
    if len(weeks) < WEEKS:
        sys.exit(f"only {len(weeks)} weeks")
    if date.today() - date.fromisoformat(weeks[-1]["date"]) > timedelta(days=45):
        sys.exit(f"stale data, last week is {weeks[-1]['date']}")
    for week in weeks:
        for fuel in COLUMNS:
            if not 1 < week.get(fuel, 5) < 15:
                sys.exit(f"implausible price {week}")


def main():
    data = open(sys.argv[2], "rb").read() if len(sys.argv) > 2 else download()
    result = {
        "source": "European Commission, Weekly Oil Bulletin",
        "url": PAGE,
        "unit": "PLN per litre, average pump price in Poland, taxes included",
        "weeks": convert(data),
    }
    with open(sys.argv[1], "w", encoding="utf-8") as file:
        json.dump(result, file, separators=(",", ":"))
        file.write("\n")
    print(result["weeks"][-1])


if __name__ == "__main__":
    main()
