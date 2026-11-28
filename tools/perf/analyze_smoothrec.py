#!/usr/bin/env python3
"""Compare SmoothRec diagnostic logs using only the Python standard library."""

from __future__ import annotations

import argparse
import csv
import math
import re
import statistics
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Iterable


TOKEN_RE = re.compile(
    r"(?P<key>[A-Za-z][A-Za-z0-9_]*)="
    r"(?P<value>-?\d+(?:\.\d+)?|NA|true|false|[A-Za-z_][A-Za-z0-9_.+-]*)"
    r"(?P<unit>[A-Za-z%]+)?"
)
RESOLUTION_RE = re.compile(r"\bres=(?P<value>\d+x\d+)")
SKEW_RE = re.compile(r"delta inicial=(?P<value>\d+(?:\.\d+)?)\s*ms")


@dataclass
class Dataset:
    label: str
    path: Path
    samples: list[dict[str, float | str]]
    summary: dict[str, float | str]
    av_start_skew_ms: float | None


KEY_MAP = {
    "captura": "capture_fps",
    "encoder": "encoder_fps",
    "res": "resolution",
    "targetFps": "target_fps",
    "audio": "audio_source",
    "nativeMixerBuild": "native_mixer_build",
    "nativeMixerUsed": "native_mixer_used",
    "obsoletos": "dropped_frames",
    "colaMax": "capture_backlog_max",
    "edadMax": "max_frame_age_ms",
    "huecosPTS": "pts_gap_frames",
    "huecoMax": "max_pts_gap_ms",
    "escrituraMax": "max_write_ms",
    "entregasLentas": "slow_encoder_deliveries",
    "entregaMax": "max_encoder_delivery_ms",
    "escriturasLentas": "slow_writes",
    "temp": "thermal_status",
    "tiempoActivoMs": "active_ms",
    "cpuProcesoPct": "cpu_percent_one_core",
    "cpuDeltaMs": "cpu_delta_ms",
    "pssKb": "pss_kb",
}


def parse_tokens(line: str) -> dict[str, float | str]:
    values: dict[str, float | str] = {}
    for match in TOKEN_RE.finditer(line):
        raw = match.group("value")
        value: float | str
        if raw in {"NA", "true", "false"} or raw[0].isalpha() or raw[0] == "_":
            value = raw
        else:
            value = float(raw)
        key = match.group("key")
        values[KEY_MAP.get(key, key)] = value
    resolution_match = RESOLUTION_RE.search(line)
    if resolution_match:
        values["resolution"] = resolution_match.group("value")
    return values


def number(value: float | str | None) -> float | None:
    if value is None or isinstance(value, str) or not math.isfinite(value) or value < 0:
        return None
    return value


def load_dataset(label: str, path: Path) -> Dataset:
    samples: list[dict[str, float | str]] = []
    summary: dict[str, float | str] = {}
    av_start_skew_ms: float | None = None
    try:
        lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
    except OSError as exc:
        raise ValueError(f"No se pudo leer {path}: {exc}") from exc

    for line in lines:
        if "Telemetría:" in line:
            row = parse_tokens(line)
            if row:
                samples.append(row)
        elif "Rendimiento:" in line:
            summary.update(parse_tokens(line))
        elif "Mezclador:" in line:
            summary.update(parse_tokens(line))
        elif "Muxer: origen común=" in line:
            match = SKEW_RE.search(line)
            if match:
                av_start_skew_ms = float(match.group("value"))

    return Dataset(label, path, samples, summary, av_start_skew_ms)


def percentile(values: list[float], quantile: float) -> float | None:
    if not values:
        return None
    ordered = sorted(values)
    index = max(0, math.ceil(quantile * len(ordered)) - 1)
    return ordered[index]


def values_for(dataset: Dataset, key: str) -> list[float]:
    return [value for row in dataset.samples if (value := number(row.get(key))) is not None]


def positive_values_for(dataset: Dataset, key: str) -> list[float]:
    return [value for value in values_for(dataset, key) if value > 0]


def final_or_summary(dataset: Dataset, key: str) -> float | None:
    summary_value = number(dataset.summary.get(key))
    if summary_value is not None:
        return summary_value
    for row in reversed(dataset.samples):
        value = number(row.get(key))
        if value is not None:
            return value
    return None


def duration_minutes(dataset: Dataset) -> float | None:
    values = values_for(dataset, "active_ms")
    if not values:
        return None
    elapsed_ms = max(values)
    return elapsed_ms / 60_000.0 if elapsed_ms > 0 else None


def rate_per_minute(dataset: Dataset, key: str) -> float | None:
    total = final_or_summary(dataset, key)
    duration = duration_minutes(dataset)
    if total is None or duration is None:
        return None
    return total / duration


def dataset_metrics(dataset: Dataset) -> dict[str, float | None]:
    capture_fps = positive_values_for(dataset, "capture_fps")
    capture_observed = bool(capture_fps)
    fps = values_for(dataset, "encoder_fps")
    cpu = values_for(dataset, "cpu_percent_one_core")
    pss = values_for(dataset, "pss_kb")
    age = values_for(dataset, "max_frame_age_ms")
    writes = values_for(dataset, "max_write_ms")
    pts_gap = values_for(dataset, "max_pts_gap_ms")
    thermal = values_for(dataset, "thermal_status")
    return {
        "capture_fps_p05": percentile(capture_fps, 0.05),
        "capture_fps_median": statistics.median(capture_fps) if capture_fps else None,
        "fps_p05": percentile(fps, 0.05),
        "fps_median": statistics.median(fps) if fps else None,
        "dropped_per_min": rate_per_minute(dataset, "dropped_frames") if capture_observed else None,
        "pts_gaps_per_min": rate_per_minute(dataset, "pts_gap_frames"),
        "slow_encoder_deliveries_per_min": rate_per_minute(dataset, "slow_encoder_deliveries"),
        "slow_writes_per_min": rate_per_minute(dataset, "slow_writes"),
        "cpu_p95": percentile(cpu, 0.95),
        "pss_p95_mb": (percentile(pss, 0.95) / 1024.0) if pss else None,
        "max_frame_age_ms": max(age) if age and capture_observed else None,
        "max_pts_gap_ms": max(pts_gap) if pts_gap else None,
        "max_encoder_delivery_ms": final_or_summary(dataset, "max_encoder_delivery_ms"),
        "max_write_ms": max(writes) if writes else None,
        "thermal_max": max(thermal) if thermal else None,
        "av_start_skew_ms": dataset.av_start_skew_ms,
    }


METRICS = [
    ("capture_fps_p05", "FPS de captura p05 (solo cuando se mide)", "higher"),
    ("capture_fps_median", "FPS de captura, mediana (solo cuando se mide)", "higher"),
    ("fps_p05", "FPS encoder, percentil 5", "higher"),
    ("fps_median", "FPS encoder, mediana", "higher"),
    ("dropped_per_min", "Frames obsoletos por minuto", "lower"),
    ("pts_gaps_per_min", "Huecos PTS por minuto", "lower"),
    ("slow_encoder_deliveries_per_min", "Entregas lentas al encoder por minuto", "lower"),
    ("slow_writes_per_min", "Escrituras lentas al muxer por minuto", "lower"),
    ("cpu_p95", "CPU del proceso p95 (% de un núcleo)", "lower"),
    ("pss_p95_mb", "PSS p95 (MiB)", "lower"),
    ("max_frame_age_ms", "Edad máxima de frame (ms)", "lower"),
    ("max_pts_gap_ms", "Hueco máximo PTS (ms)", "lower"),
    ("max_encoder_delivery_ms", "Entrega máxima de paquete al muxer (ms)", "lower"),
    ("max_write_ms", "Escritura máxima al muxer (ms)", "lower"),
    ("thermal_max", "Estado térmico máximo (ordinal Android)", "ordinal"),
    ("av_start_skew_ms", "Desfase inicial A/V reportado por muxer (ms)", "lower"),
]


def compare_status(before: float | None, after: float | None, direction: str) -> str:
    if before is None or after is None:
        return "sin datos"
    if direction == "ordinal":
        if after > before:
            return "regresión: subió un nivel"
        if after < before:
            return "mejora: bajó un nivel"
        return "mismo nivel"
    if direction == "higher":
        change = (after - before) / abs(before) if before != 0 else (0.0 if after == 0 else 1.0)
    else:
        change = (before - after) / abs(before) if before != 0 else (0.0 if after == 0 else -1.0)
    if change <= -0.05:
        return "regresión ≥5%"
    if change >= 0.05:
        return "mejora ≥5%"
    return "variación <5%"


def fmt(value: float | None) -> str:
    if value is None or not math.isfinite(value):
        return "n/d"
    return f"{value:.2f}" if abs(value) < 100 else f"{value:.1f}"


def write_csv(path: Path, datasets: Iterable[Dataset]) -> None:
    fields = [
        "label", "source_file", "sample", "active_ms", "resolution", "target_fps",
        "audio_source", "native_mixer", "capture_fps", "encoder_fps", "dropped_frames",
        "pts_gap_frames", "cpu_percent_one_core", "cpu_delta_ms", "pss_kb", "thermal_status",
    ]
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as stream:
        writer = csv.DictWriter(stream, fieldnames=fields)
        writer.writeheader()
        for dataset in datasets:
            for index, row in enumerate(dataset.samples, start=1):
                writer.writerow({
                    "label": dataset.label,
                    "source_file": str(dataset.path),
                    "sample": index,
                    **{field: row.get(field, "") for field in fields[3:]},
                })


def render_report(datasets: list[Dataset]) -> str:
    metrics = {dataset.label: dataset_metrics(dataset) for dataset in datasets}
    lines = [
        "# Informe comparativo de SmoothRec",
        "",
        "Las métricas se derivan de líneas `Telemetría:` y `Rendimiento:` de los diagnósticos.",
        "PSS es memoria proporcional del proceso. CPU es porcentaje de un núcleo lógico.",
        "FPS p05 es el percentil 5 de las muestras de FPS del encoder.",
        "",
        "## Sesiones",
        "",
        "| Variante | Archivo | Muestras | Resolución | Objetivo | Audio | JNI build/usado | Duración activa |",
        "|---|---|---:|---:|---:|---|---|---:|",
    ]
    for dataset in datasets:
        last = dataset.samples[-1] if dataset.samples else {}
        duration = duration_minutes(dataset)
        audio_source = dataset.summary.get("audio_source", last.get("audio_source", "n/d"))
        native_build = dataset.summary.get("native_mixer_build", last.get("native_mixer_build", "n/d"))
        native_used = dataset.summary.get("native_mixer_used", last.get("native_mixer_used", "n/d"))
        lines.append(
            f"| {dataset.label} | `{dataset.path}` | {len(dataset.samples)} "
            f"| {last.get('resolution', 'n/d')} | {last.get('target_fps', 'n/d')} "
            f"| {audio_source} | {native_build}/{native_used} "
            f"| {fmt(duration)} min |"
        )

    lines.extend([
        "",
        "## Métricas",
        "",
        "| Métrica | " + " | ".join(dataset.label for dataset in datasets) + " |",
        "|---|" + "---:|" * len(datasets),
    ])
    for key, title, _direction in METRICS:
        lines.append("| " + title + " | " + " | ".join(fmt(metrics[d.label][key]) for d in datasets) + " |")

    if len(datasets) >= 2:
        baseline = datasets[0]
        for candidate in datasets[1:]:
            lines.extend([
                "",
                f"## Comparación: {candidate.label} frente a {baseline.label}",
                "",
                "| Métrica | Resultado | Estado |",
                "|---|---:|---|",
            ])
            for key, title, direction in METRICS:
                before = metrics[baseline.label][key]
                after = metrics[candidate.label][key]
                if before is None or after is None:
                    result = "n/d"
                else:
                    result = f"{fmt(before)} → {fmt(after)}"
                lines.append(f"| {title} | {result} | {compare_status(before, after, direction)} |")

    lines.extend([
        "",
        "## Lectura y límites",
        "",
        "- Para atribuir diferencias al cambio, las sesiones deben usar el mismo dispositivo, "
        "versión Android, resolución, FPS objetivo, bitrate, fuente de audio y estado de marca de agua.",
        "- El muestreo PSS/CPU comienza después de iniciar la sesión; el primer CPU es línea base y "
        "no se incluye en percentiles. El muestreo se pausa junto con la grabación.",
        "- `capture_fps=0` puede significar que no se midió esa ruta (por ejemplo, sin marca de agua), "
        "no que la captura haya sido a cero FPS.",
        "- El desfase inicial A/V es el informado por el muxer; no sustituye la comprobación perceptual "
        "de labios/sonido ni una inspección de PTS de todas las muestras del MP4.",
        "- Si `JNI build/usado` muestra `true/false`, esa sesión no ejecutó el mezclador nativo y no "
        "sirve como prueba de rendimiento JNI.",
        "- Un cambio menor al 5% se etiqueta como variación pequeña; el umbral no representa "
        "significancia estadística ni una garantía de rendimiento.",
        "- No se atribuye ninguna mejora sin sesiones reales y comparables en dispositivo.",
        "",
    ])
    return "\n".join(lines)


def parse_input(spec: str) -> tuple[str, Path]:
    if "=" not in spec:
        raise argparse.ArgumentTypeError("Usa etiqueta=ruta, por ejemplo kotlin=antes.txt")
    label, raw_path = spec.split("=", 1)
    if not label.strip() or not raw_path.strip():
        raise argparse.ArgumentTypeError("La etiqueta y la ruta no pueden estar vacías")
    return label.strip(), Path(raw_path.strip())


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--input", action="append", type=parse_input, required=True,
                        metavar="ETIQUETA=ARCHIVO", help="Diagnóstico; repetir para comparar")
    parser.add_argument("--report", type=Path, required=True, help="Ruta de salida Markdown")
    parser.add_argument("--csv", type=Path, help="Ruta opcional para muestras normalizadas CSV")
    args = parser.parse_args(argv)

    try:
        datasets = [load_dataset(label, path) for label, path in args.input]
        if len({dataset.label for dataset in datasets}) != len(datasets):
            raise ValueError("Las etiquetas de entrada deben ser únicas")
        if not any(dataset.samples for dataset in datasets):
            raise ValueError("No se encontraron líneas 'Telemetría:' en los diagnósticos")
        report = render_report(datasets)
        args.report.parent.mkdir(parents=True, exist_ok=True)
        args.report.write_text(report, encoding="utf-8")
        if args.csv:
            write_csv(args.csv, datasets)
    except (OSError, ValueError) as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 2

    print(f"Informe: {args.report}")
    if args.csv:
        print(f"Muestras CSV: {args.csv}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
