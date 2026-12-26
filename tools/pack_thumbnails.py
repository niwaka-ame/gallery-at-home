"""Package the generated WebP previews by museum, in a stable order without recompression."""
import json
import re
from collections import defaultdict
from pathlib import Path
from zipfile import ZipFile, ZipInfo

root = Path(__file__).resolve().parents[1]
source = root / "build/thumbs"
dest = root / "artwork/thumbnails"
catalogue = json.loads((root / "app/src/main/assets/collection.json").read_text(encoding="utf-8"))
groups = defaultdict(list)
for work in catalogue["works"]:
    uid, museum = work["id"], work["museum"]
    if not re.fullmatch("[A-Z0-9]+", museum) or Path(uid).name != uid:
        raise ValueError(f"Invalid artwork reference {uid!r}")
    path = source / (uid + ".webp")
    if not path.is_file():
        raise FileNotFoundError(path)
    groups[museum].append(path)

dest.mkdir(parents=True, exist_ok=True)
for museum, paths in sorted(groups.items()):
    out = dest / (museum + ".zip")
    with ZipFile(out.with_suffix(".tmp"), "w") as bundle:
        for path in sorted(paths):
            bundle.writestr(ZipInfo("thumbs/" + path.name), path.read_bytes())
    out.with_suffix(".tmp").replace(out)
    print(f"{out.name}  {len(paths)} thumbnails")
