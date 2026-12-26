"""Export the image attribution manifest from the app's self-contained catalogue."""
from pathlib import Path
import json
import csv

root = Path(__file__).resolve().parents[1]
catalogue = json.loads((root / "app/src/main/assets/collection.json").read_text(encoding="utf-8"))
fields = ["id", "artist", "title", "date", "museum_name", "accession_number", "photographer",
          "image_source", "image_source_url", "record_url", "rights", "rights_url", "credit_line",
          "checked_on", "changes"]
with (root / "CREDITS.csv").open("w", newline="", encoding="utf-8-sig") as output:
    writer = csv.DictWriter(output, fields, extrasaction="ignore")
    writer.writeheader()
    for work in catalogue["works"]:
        work["changes"] = ("Resized from a JPEG preview and converted to WebP for the grid. "
                           "Menu cards can display details. Full viewing preserves the source frame.")
        if work["id"] == catalogue["hero"]:
            work["changes"] += " A detail is used in the home page and launcher banner."
        writer.writerow(work)
