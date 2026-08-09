"""Generate the bundled Android TV PDF Display setup guide."""

from __future__ import annotations

import argparse
import html
import os
import re
from dataclasses import dataclass
from pathlib import Path

from reportlab import rl_config
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import portrait
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import inch
from reportlab.platypus import PageBreak, Paragraph, SimpleDocTemplate, Spacer


rl_config.invariant = True


PROJECT_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_SOURCE = PROJECT_ROOT / "docs" / "setup-guide.md"
DEFAULT_OUTPUT = (
    PROJECT_ROOT
    / "app"
    / "src"
    / "main"
    / "assets"
    / "pdfs"
    / "android_tv_pdf_display_setup_guide.pdf"
)

PAGE_SIZE = portrait((6.75 * inch, 12 * inch))
TITLE = "Android TV PDF Display Setup Guide"
NAVY = colors.HexColor("#0B172A")
BLUE = colors.HexColor("#2F7DE1")
TEAL = colors.HexColor("#2AB7A9")
PALE = colors.HexColor("#EEF4FA")
INK = colors.HexColor("#17243A")
MUTED = colors.HexColor("#52657A")


@dataclass(frozen=True)
class Section:
    title: str
    lines: tuple[str, ...]


def _parse_source(source: Path) -> tuple[str, tuple[str, ...], list[Section]]:
    title = ""
    intro: list[str] = []
    sections: list[Section] = []
    current_title: str | None = None
    current_lines: list[str] = []

    for raw_line in source.read_text(encoding="utf-8").splitlines():
        line = raw_line.rstrip()
        if line.startswith("# "):
            title = line[2:].strip()
        elif line.startswith("## "):
            if current_title is not None:
                sections.append(Section(current_title, tuple(current_lines)))
            current_title = line[3:].strip()
            current_lines = []
        elif current_title is None:
            if line:
                intro.append(line)
        else:
            current_lines.append(line)

    if current_title is not None:
        sections.append(Section(current_title, tuple(current_lines)))
    if not title or not sections:
        raise ValueError("Setup guide source must contain a title and sections")
    return title, tuple(intro), sections


def _inline_markup(text: str) -> str:
    escaped = html.escape(text)
    escaped = re.sub(r"\*\*(.+?)\*\*", r"<b>\1</b>", escaped)
    escaped = re.sub(r"`(.+?)`", r'<font name="Courier">\1</font>', escaped)
    return escaped


def _styles() -> dict[str, ParagraphStyle]:
    base = getSampleStyleSheet()
    return {
        "cover_title": ParagraphStyle(
            "CoverTitle",
            parent=base["Title"],
            fontName="Helvetica-Bold",
            fontSize=30,
            leading=35,
            textColor=colors.white,
            alignment=TA_LEFT,
            spaceAfter=22,
        ),
        "cover_body": ParagraphStyle(
            "CoverBody",
            parent=base["BodyText"],
            fontName="Helvetica",
            fontSize=14,
            leading=21,
            textColor=PALE,
            alignment=TA_LEFT,
        ),
        "section": ParagraphStyle(
            "Section",
            parent=base["Heading1"],
            fontName="Helvetica-Bold",
            fontSize=23,
            leading=28,
            textColor=NAVY,
            spaceAfter=16,
        ),
        "body": ParagraphStyle(
            "Body",
            parent=base["BodyText"],
            fontName="Helvetica",
            fontSize=11.5,
            leading=17,
            textColor=INK,
            spaceAfter=10,
        ),
        "bullet": ParagraphStyle(
            "Bullet",
            parent=base["BodyText"],
            fontName="Helvetica",
            fontSize=11.2,
            leading=16.5,
            leftIndent=18,
            firstLineIndent=-10,
            textColor=INK,
            spaceAfter=7,
        ),
        "tip": ParagraphStyle(
            "Tip",
            parent=base["BodyText"],
            fontName="Helvetica-Bold",
            fontSize=11.5,
            leading=17,
            leftIndent=16,
            rightIndent=16,
            borderColor=TEAL,
            borderWidth=1,
            borderPadding=12,
            backColor=PALE,
            textColor=NAVY,
            spaceBefore=8,
            spaceAfter=12,
        ),
    }


def _draw_cover(canvas, document) -> None:
    width, height = PAGE_SIZE
    canvas.saveState()
    canvas.setTitle(TITLE)
    canvas.setAuthor("Android TV PDF Display contributors")
    canvas.setSubject("Offline Android TV PDF slideshow setup and operation")
    canvas.setFillColor(NAVY)
    canvas.rect(0, 0, width, height, stroke=0, fill=1)
    canvas.setFillColor(BLUE)
    canvas.roundRect(0.62 * inch, height - 2.05 * inch, width - 1.24 * inch, 0.12 * inch, 0.06 * inch, stroke=0, fill=1)
    canvas.setFillColor(TEAL)
    canvas.roundRect(0.62 * inch, 0.82 * inch, 1.55 * inch, 0.12 * inch, 0.06 * inch, stroke=0, fill=1)
    canvas.setFillColor(PALE)
    canvas.setFont("Helvetica", 9)
    canvas.drawString(0.62 * inch, 0.55 * inch, "OFFLINE  |  PORTRAIT-FIRST  |  ANDROID TV")
    canvas.restoreState()


def _draw_content_page(canvas, document) -> None:
    width, height = PAGE_SIZE
    canvas.saveState()
    canvas.setTitle(TITLE)
    canvas.setFillColor(colors.white)
    canvas.rect(0, 0, width, height, stroke=0, fill=1)
    canvas.setFillColor(NAVY)
    canvas.rect(0, height - 0.62 * inch, width, 0.62 * inch, stroke=0, fill=1)
    canvas.setFillColor(TEAL)
    canvas.rect(0, height - 0.68 * inch, width, 0.06 * inch, stroke=0, fill=1)
    canvas.setFillColor(colors.white)
    canvas.setFont("Helvetica-Bold", 10)
    canvas.drawString(0.55 * inch, height - 0.39 * inch, "ANDROID TV PDF DISPLAY")
    canvas.setFillColor(MUTED)
    canvas.setFont("Helvetica", 9)
    canvas.drawRightString(width - 0.55 * inch, 0.42 * inch, f"{document.page}")
    canvas.setStrokeColor(colors.HexColor("#D9E3EE"))
    canvas.line(0.55 * inch, 0.58 * inch, width - 0.55 * inch, 0.58 * inch)
    canvas.restoreState()


def _section_flowables(section: Section, styles: dict[str, ParagraphStyle]):
    yield Paragraph(_inline_markup(section.title), styles["section"])
    for line in section.lines:
        if not line:
            yield Spacer(1, 4)
        elif line.startswith("> "):
            yield Paragraph(_inline_markup(line[2:]), styles["tip"])
        elif re.match(r"^\d+\. ", line):
            number, text = line.split(". ", 1)
            yield Paragraph(f"<b>{number}.</b> {_inline_markup(text)}", styles["bullet"])
        elif line.startswith("- "):
            yield Paragraph(f"<b>+</b> {_inline_markup(line[2:])}", styles["bullet"])
        else:
            yield Paragraph(_inline_markup(line), styles["body"])


def generate(output_path: Path = DEFAULT_OUTPUT, source_path: Path = DEFAULT_SOURCE) -> Path:
    output_path = Path(output_path)
    source_path = Path(source_path)
    title, intro, sections = _parse_source(source_path)
    if title != TITLE:
        raise ValueError(f"Unexpected setup guide title: {title}")

    output_path.parent.mkdir(parents=True, exist_ok=True)
    temporary = output_path.with_suffix(output_path.suffix + ".tmp")
    styles = _styles()
    document = SimpleDocTemplate(
        str(temporary),
        pagesize=PAGE_SIZE,
        title=TITLE,
        author="Android TV PDF Display contributors",
        subject="Offline Android TV PDF slideshow setup and operation",
        leftMargin=0.62 * inch,
        rightMargin=0.62 * inch,
        topMargin=1.05 * inch,
        bottomMargin=0.78 * inch,
    )

    story = [Spacer(1, 1.1 * inch), Paragraph(title, styles["cover_title"])]
    for paragraph in intro:
        story.append(Paragraph(_inline_markup(paragraph), styles["cover_body"]))
        story.append(Spacer(1, 10))
    story.append(PageBreak())
    for index, section in enumerate(sections):
        story.extend(_section_flowables(section, styles))
        if index != len(sections) - 1:
            story.append(PageBreak())

    document.build(story, onFirstPage=_draw_cover, onLaterPages=_draw_content_page)
    os.replace(temporary, output_path)
    return output_path


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, default=DEFAULT_SOURCE)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    arguments = parser.parse_args()
    print(generate(arguments.output, arguments.source))


if __name__ == "__main__":
    main()
