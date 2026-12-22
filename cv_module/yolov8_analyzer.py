#!/usr/bin/env python3
"""
Modulo Computer Vision YOLOv8 + Human-in-the-Loop (HITL) per 2Good2BeWasted (Gruppo 64).
Allineato a: RF-07, RNF-03 (tasso falsi positivi <= 10%), CU-12, Diagrammi-UML p.13.

Uso CLI:
    python yolov8_analyzer.py --images img1.png img2.png ... --conf 0.70 --imgsz 1280
"""

import argparse
import hashlib
import json
import sys
from pathlib import Path
from typing import Any, Dict, List

COMPONENTS_ORDER = [
    "SCHERMO",
    "BATTERIA",
    "SCHEDA_MADRE",
    "SUB_BOARD",
    "FLEX",
    "PORTA_USB",
]

WEIGHTS = {
    "SCHERMO": 0.30,
    "BATTERIA": 0.30,
    "SCHEDA_MADRE": None,  # Regola critica: se gravità >= 0.80 => R = 1.00
    "SUB_BOARD": 0.15,
    "FLEX": 0.15,
    "PORTA_USB": 0.10,
}


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(8192), b""):
            h.update(chunk)
    return h.hexdigest()


def analyze_with_yolo(image_paths: List[str], weights_path: str, conf: float, imgsz: int) -> List[Dict[str, Any]]:
    try:
        from ultralytics import YOLO  # type: ignore
    except ImportError:
        return []

    model = YOLO(weights_path)
    results = []
    for idx, img_path in enumerate(image_paths):
        component = COMPONENTS_ORDER[idx] if idx < len(COMPONENTS_ORDER) else f"EXTRA_{idx}"
        preds = model.predict(source=img_path, imgsz=imgsz, conf=conf, verbose=False)
        boxes_out = []
        max_severity = 0.0
        for r in preds:
            for b in r.boxes:
                score = float(b.conf[0])
                if score < conf:
                    continue
                xyxy = [round(float(v), 1) for v in b.xyxy[0].tolist()]
                cls_id = int(b.cls[0])
                label = str(r.names.get(cls_id, "difetto"))
                severity = round(min(1.0, max(0.0, score)), 2)
                max_severity = max(max_severity, severity)
                boxes_out.append({
                    "label": label,
                    "confidence": round(score, 3),
                    "severity": severity,
                    "bbox": xyxy,
                })
        results.append({
            "component": component,
            "image": img_path,
            "sha256": sha256_file(Path(img_path)),
            "max_severity": max_severity,
            "detections": boxes_out,
            "hitl_override": False,
        })
    return results


def compute_repairability(indice_ue: float, severities: Dict[str, float]) -> Dict[str, Any]:
    mb_sev = severities.get("SCHEDA_MADRE", 0.0)
    if mb_sev >= 0.80:
        r_value = 1.00
        danno = 1.00
        salute = 0.00
    else:
        danno = sum(
            (w * severities.get(comp, 0.0))
            for comp, w in WEIGHTS.items()
            if w is not None
        )
        salute = max(0.0, 1.0 - danno)
        r_value = round(1.0 + (indice_ue - 1.0) * salute, 2)

    if r_value >= 4.20:
        classe, loop = "CLASSE_A", "LOOP_A_RICONDIZIONAMENTO"
    elif r_value >= 3.40:
        classe, loop = "CLASSE_B", "LOOP_A_RICONDIZIONAMENTO"
    elif r_value >= 2.60:
        classe, loop = "CLASSE_C", "LOOP_A_RICONDIZIONAMENTO"
    elif r_value >= 1.80:
        classe, loop = "CLASSE_D", "LOOP_B_RICICLO_MATERIE_PRIME"
    else:
        classe, loop = "CLASSE_E", "LOOP_B_RICICLO_MATERIE_PRIME"

    return {
        "indiceUE": indice_ue,
        "dannoTotale": round(danno, 4),
        "saluteResidua": round(salute, 4),
        "valoreR": r_value,
        "classeAssegnata": classe,
        "percorso": loop,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Analizzatore YOLOv8 per 2Good2BeWasted")
    parser.add_argument("--images", nargs="+", required=True, help="Percorsi delle 6 immagini nell'ordine standard")
    parser.add_argument("--weights", default="yolov8n.pt", help="Percorso pesi YOLOv8")
    parser.add_argument("--conf", type=float, default=0.70, help="Soglia confidenza minima (RNF-03)")
    parser.add_argument("--imgsz", type=int, default=1280, help="Risoluzione di inferenza")
    parser.add_argument("--indice-ue", type=float, default=4.0, help="Indice di riparabilità UE dal DPP")
    args = parser.parse_args()

    if len(args.images) != 6:
        print(json.dumps({"error": "Sono richieste esattamente 6 immagini nell'ordine standard"}), file=sys.stderr)
        return 1

    output = analyze_with_yolo(args.images, args.weights, args.conf, args.imgsz)
    if not output:
        print(json.dumps({
            "warning": "Libreria ultralytics non installata: utilizzare il motore integrato Java AnalisiComputerVision.",
            "expectedOrder": COMPONENTS_ORDER,
        }))
        return 0

    sev_map = {item["component"]: item["max_severity"] for item in output}
    summary = compute_repairability(args.indice_ue, sev_map)
    print(json.dumps({"detections": output, "summary": summary}, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
