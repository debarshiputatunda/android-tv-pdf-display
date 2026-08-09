import tempfile
import unittest
from pathlib import Path

from pypdf import PdfReader

from tools.setup_guide.generate import generate


class SetupGuideGenerationTest(unittest.TestCase):
    def test_generate_creates_complete_setup_guide(self):
        with tempfile.TemporaryDirectory() as directory:
            output = generate(Path(directory) / "guide.pdf")
            reader = PdfReader(output)
            text = "\n".join(page.extract_text() or "" for page in reader.pages)

            self.assertEqual(
                reader.metadata.title,
                "Android TV PDF Display Setup Guide",
            )
            self.assertGreaterEqual(len(reader.pages), 4)
            for heading in (
                "Install the app",
                "Import PDFs",
                "Build your playlist",
                "Display settings",
                "Remote controls",
                "Startup options",
                "Privacy and limitations",
            ):
                self.assertIn(heading, text)

    def test_generate_is_reproducible(self):
        with tempfile.TemporaryDirectory() as directory:
            first = generate(Path(directory) / "first.pdf")
            second = generate(Path(directory) / "second.pdf")

            self.assertEqual(first.read_bytes(), second.read_bytes())


if __name__ == "__main__":
    unittest.main()
