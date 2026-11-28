import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from io import StringIO
from pathlib import Path


sys.path.insert(0, str(Path(__file__).resolve().parent))
import analyze_smoothrec as analyzer  # noqa: E402


class SmoothRecAnalyzerTests(unittest.TestCase):
    def test_parse_tokens_keeps_units_and_metadata(self):
        row = analyzer.parse_tokens(
            "Telemetría: captura=0fps encoder=58fps res=1080x2400 targetFps=60 "
            "audio=mixed nativeMixerBuild=true nativeMixerUsed=true "
            "cpuProcesoPct=23.5 pssKb=184320"
        )
        self.assertEqual(row["encoder_fps"], 58.0)
        self.assertEqual(row["resolution"], "1080x2400")
        self.assertEqual(row["target_fps"], 60.0)
        self.assertEqual(row["audio_source"], "mixed")
        self.assertEqual(row["native_mixer_build"], "true")
        self.assertEqual(row["cpu_percent_one_core"], 23.5)
        self.assertEqual(row["pss_kb"], 184320.0)

    def test_loads_samples_summary_and_muxer_start_skew(self):
        content = "\n".join([
            "12:00:00.000 Telemetría: captura=60fps encoder=60fps tiempoActivoMs=10000 "
            "cpuProcesoPct=NA pssKb=170000",
            "12:00:10.000 Telemetría: captura=59fps encoder=58fps tiempoActivoMs=20000 "
            "cpuProcesoPct=30.0 pssKb=180000",
            "12:00:10.100 Muxer: origen común=123 us, delta inicial=8 ms",
            "12:00:11.000 Rendimiento: captura=60fps obsoletos=4 huecosPTS=2",
            "12:00:11.100 Mezclador: audio=mixed nativeMixerBuild=true nativeMixerUsed=true",
        ])
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "diagnostico.txt"
            path.write_text(content, encoding="utf-8")
            dataset = analyzer.load_dataset("kotlin", path)

        self.assertEqual(len(dataset.samples), 2)
        self.assertEqual(dataset.summary["dropped_frames"], 4.0)
        self.assertEqual(dataset.summary["native_mixer_used"], "true")
        self.assertEqual(dataset.av_start_skew_ms, 8.0)
        metrics = analyzer.dataset_metrics(dataset)
        self.assertEqual(metrics["fps_median"], 59.0)
        self.assertAlmostEqual(metrics["dropped_per_min"], 12.0)
        self.assertEqual(metrics["cpu_p95"], 30.0)
        self.assertEqual(metrics["av_start_skew_ms"], 8.0)

    def test_regression_threshold_handles_zero_baseline(self):
        self.assertEqual(analyzer.compare_status(60.0, 56.0, "higher"), "regresión ≥5%")
        self.assertEqual(analyzer.compare_status(0.0, 1.0, "lower"), "regresión ≥5%")
        self.assertEqual(analyzer.compare_status(None, 1.0, "lower"), "sin datos")
        self.assertEqual(analyzer.compare_status(1.0, 2.0, "ordinal"), "regresión: subió un nivel")

    def test_report_marks_missing_capture_fps_as_unavailable_without_zero_fps_claim(self):
        dataset = analyzer.Dataset(
            label="sin-watermark",
            path=Path("diagnostico.txt"),
            samples=[{
                "capture_fps": 0.0,
                "encoder_fps": 60.0,
                "active_ms": 10_000.0,
                "dropped_frames": 0.0,
                "max_frame_age_ms": 0.0,
            }],
            summary={},
            av_start_skew_ms=None,
        )
        report = analyzer.render_report([dataset])
        self.assertIn("FPS de captura p05 (solo cuando se mide) | n/d", report)
        self.assertIn("no que la captura haya sido a cero FPS", report)
        self.assertIsNone(analyzer.dataset_metrics(dataset)["dropped_per_min"])
        self.assertIsNone(analyzer.dataset_metrics(dataset)["max_frame_age_ms"])

    def test_report_compares_two_labeled_sessions(self):
        before = analyzer.Dataset(
            "kotlin", Path("before.txt"), [{"encoder_fps": 60.0, "active_ms": 60_000.0}], {}, None
        )
        after = analyzer.Dataset(
            "jni", Path("after.txt"), [{"encoder_fps": 54.0, "active_ms": 60_000.0}], {}, None
        )
        report = analyzer.render_report([before, after])
        self.assertIn("Comparación: jni frente a kotlin", report)
        self.assertIn("regresión ≥5%", report)

    def test_cli_writes_markdown_and_csv(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            diagnostic = root / "diagnostico.txt"
            report = root / "resultados" / "comparacion.md"
            csv_path = root / "resultados" / "muestras.csv"
            diagnostic.write_text(
                "12:00:00.000 Telemetría: encoder=59fps tiempoActivoMs=10000 "
                "cpuProcesoPct=20.0 pssKb=160000\n",
                encoding="utf-8",
            )
            with redirect_stdout(StringIO()):
                exit_code = analyzer.main([
                    "--input", f"kotlin={diagnostic}",
                    "--report", str(report),
                    "--csv", str(csv_path),
                ])
            self.assertEqual(exit_code, 0)
            self.assertIn("FPS encoder", report.read_text(encoding="utf-8"))
            self.assertIn("encoder_fps", csv_path.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
