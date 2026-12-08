# -*- coding: utf-8 -*-
"""Build the Part 2 report. Run once, then this file can be deleted."""
from pathlib import Path

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_LINE_SPACING
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor
from PIL import Image, ImageDraw, ImageFont

OUT = Path(__file__).resolve().parent / "CS6451-Part2-Report.docx"
FIG = Path(__file__).resolve().parent / "figures"
FIG.mkdir(exist_ok=True)

NAVY = (28, 47, 68)
TEAL = (36, 84, 104)
RULE = (180, 188, 196)
INK = (20, 24, 28)
MUTED = (70, 78, 88)
PAPER = (255, 255, 255)
WASH = (244, 247, 249)


def font(size, bold=False):
    name = "calibrib.ttf" if bold else "calibri.ttf"
    return ImageFont.truetype(rf"C:\Windows\Fonts\{name}", size)


def wrap(draw, text, fnt, width):
    lines, cur = [], ""
    for word in text.split():
        trial = word if not cur else cur + " " + word
        if draw.textlength(trial, font=fnt) <= width:
            cur = trial
        else:
            if cur:
                lines.append(cur)
            cur = word
    if cur:
        lines.append(cur)
    return lines


def box(draw, xy, text, fill=WASH, title=None, w=None):
    x, y, x2, y2 = xy
    draw.rounded_rectangle(xy, radius=10, fill=fill, outline=NAVY, width=2)
    fnt = font(22, bold=True) if title is None else font(20)
    tf = font(22, bold=True)
    cursor = y + 14
    if title:
        draw.text((x + 16, cursor), title, font=tf, fill=NAVY)
        cursor += 32
        fnt = font(20)
    for line in wrap(draw, text, fnt, (x2 - x - 32)):
        draw.text((x + 16, cursor), line, font=fnt, fill=INK)
        cursor += 26
    return cursor


def arrow(draw, a, b):
    draw.line([a, b], fill=TEAL, width=3)
    x1, y1 = a
    x2, y2 = b
    # small head
    if abs(x2 - x1) >= abs(y2 - y1):
        s = 1 if x2 > x1 else -1
        head = [(x2, y2), (x2 - 12 * s, y2 - 7), (x2 - 12 * s, y2 + 7)]
    else:
        s = 1 if y2 > y1 else -1
        head = [(x2, y2), (x2 - 7, y2 - 12 * s), (x2 + 7, y2 - 12 * s)]
    draw.polygon(head, fill=TEAL)


def label(draw, xy, text):
    draw.text(xy, text, font=font(18), fill=MUTED)


def save(img, name):
    path = FIG / name
    img.save(path, "PNG")
    return path


def fig_monolith():
    img = Image.new("RGB", (1600, 720), PAPER)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((40, 250, 280, 390), radius=10, fill=WASH, outline=NAVY, width=2)
    d.text((78, 292), "React site", font=font(28, True), fill=NAVY)
    arrow(d, (280, 320), (360, 320))
    label(d, (286, 278), "HTTP /api")
    d.rounded_rectangle((360, 40, 1240, 680), radius=14, fill=(250, 252, 253), outline=NAVY, width=3)
    d.text((390, 58), "One Spring Boot process", font=font(26, True), fill=NAVY)
    cells = [
        (400, 130, "Auth"), (620, 130, "Customer"), (840, 130, "Fleet"),
        (400, 280, "Booking"), (620, 280, "Pricing"), (840, 280, "Payment"),
        (400, 450, "Catalog and common"),
    ]
    for x, y, t in cells:
        d.rounded_rectangle((x, y, x + 180, y + 90), radius=8, fill=WASH, outline=TEAL, width=2)
        d.text((x + 16, y + 30), t, font=font(22, True), fill=INK)
    arrow(d, (1240, 360), (1320, 360))
    d.rounded_rectangle((1320, 270, 1560, 450), radius=10, fill=WASH, outline=NAVY, width=2)
    d.text((1350, 320), "Cloudflare D1", font=font(24, True), fill=NAVY)
    d.text((1368, 358), "one schema", font=font(20), fill=MUTED)
    return save(img, "fig1-monolith.png")


def fig_classes():
    img = Image.new("RGB", (1600, 780), PAPER)
    d = ImageDraw.Draw(img)
    boxes = {
        "bs": (620, 40, 980, 150, "BookingService", "create, close"),
        "cs": (40, 280, 360, 400, "CustomerService", "checkEligibility"),
        "ps": (420, 280, 760, 400, "PricingService", "quote, simulate"),
        "pay": (840, 280, 1180, 400, "PaymentService", "hold, settle"),
        "br": (1220, 280, 1560, 400, "BookingRepository", "findFreeUnit, insert"),
        "st": (620, 520, 980, 660, "BookingState", "checkout, returnCar, close, cancel"),
        "pp": (420, 560, 760, 700, "PricingPipeline", "eight rules, one order"),
    }
    for x, y, x2, y2, title, sub in boxes.values():
        d.rounded_rectangle((x, y, x2, y2), radius=10, fill=WASH, outline=NAVY, width=2)
        d.text((x + 16, y + 28), title, font=font(24, True), fill=NAVY)
        d.text((x + 16, y + 68), sub, font=font(20), fill=MUTED)
    # arrows from BookingService down to the four collaborators
    for target, end in (("cs", (200, 280)), ("ps", (590, 280)), ("pay", (1010, 280)), ("br", (1390, 280))):
        arrow(d, (800, 150), end)
    arrow(d, (800, 150), (800, 520))
    arrow(d, (590, 400), (590, 560))
    return save(img, "fig2-classes.png")


def fig_msa():
    img = Image.new("RGB", (1600, 980), PAPER)
    d = ImageDraw.Draw(img)
    d.rounded_rectangle((40, 40, 300, 150), radius=10, fill=WASH, outline=NAVY, width=2)
    d.text((78, 72), "React site", font=font(26, True), fill=NAVY)
    arrow(d, (300, 95), (400, 95))
    # rental
    d.rounded_rectangle((400, 40, 820, 180), radius=10, fill=(232, 240, 244), outline=NAVY, width=2)
    d.text((430, 70), "Rental", font=font(26, True), fill=NAVY)
    d.text((430, 110), "booking and the free-car check", font=font(20), fill=MUTED)
    d.rounded_rectangle((860, 40, 1220, 180), radius=10, fill=WASH, outline=TEAL, width=2)
    d.text((890, 78), "Rental data", font=font(24, True), fill=NAVY)
    d.text((890, 116), "bookings and catalog", font=font(18), fill=MUTED)
    arrow(d, (820, 110), (860, 110))
    rows = [
        (300, "Customer", "eligibility", "checkEligibility", "Customer data", "customers"),
        (520, "Pricing", "eight rules, one pipe", "simulate", "Pricing data", "rules, seasons"),
        (740, "Payment", "hold, charge, release", "hold, settle", "Payment data", "payments"),
    ]
    for y, name, sub, call, store, detail in rows:
        arrow(d, (610, 180), (610, y))
        label(d, (630, y - 28), call)
        d.rounded_rectangle((400, y, 820, y + 130), radius=10, fill=(232, 240, 244), outline=NAVY, width=2)
        d.text((430, y + 28), name, font=font(26, True), fill=NAVY)
        d.text((430, y + 70), sub, font=font(20), fill=MUTED)
        d.rounded_rectangle((860, y, 1220, y + 130), radius=10, fill=WASH, outline=TEAL, width=2)
        d.text((890, y + 32), store, font=font(24, True), fill=NAVY)
        d.text((890, y + 72), detail, font=font(18), fill=MUTED)
        arrow(d, (820, y + 65), (860, y + 65))
    d.rounded_rectangle((40, 300, 340, 470), radius=10, fill=(232, 240, 244), outline=NAVY, width=2)
    d.text((60, 330), "Fleet", font=font(26, True), fill=NAVY)
    d.text((60, 372), "staff board only", font=font(20), fill=MUTED)
    d.text((60, 408), "available, maintenance, retired", font=font(18), fill=MUTED)
    d.rounded_rectangle((40, 520, 340, 660), radius=10, fill=WASH, outline=TEAL, width=2)
    d.text((60, 555), "Fleet data", font=font(24, True), fill=NAVY)
    d.text((60, 595), "its own table", font=font(18), fill=MUTED)
    arrow(d, (190, 470), (190, 520))
    d.text((40, 900), "Staff call Fleet. Rental still decides whether a car is free. Pricing does not call back.", font=font(20), fill=MUTED)
    return save(img, "fig3-msa.png")


def shade(paragraph, hex_color):
    pPr = paragraph._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:fill"), hex_color)
    pPr.append(shd)


def set_run_font(run, name, size, bold=False, italic=False, color=None):
    run.font.name = name
    run._element.rPr.rFonts.set(qn("w:eastAsia"), name)
    run.font.size = Pt(size)
    run.bold = bold
    run.italic = italic
    if color:
        run.font.color.rgb = RGBColor(*color)


def add_p(doc, text, *, size=11, bold=False, italic=False, space_after=8, space_before=0,
          align="left", font_name="Calibri", color=None):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(space_after)
    p.paragraph_format.space_before = Pt(space_before)
    p.paragraph_format.line_spacing = 1.15
    if align == "center":
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    elif align == "justify":
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    run = p.add_run(text)
    set_run_font(run, font_name, size, bold, italic, color)
    return p


def add_rich(doc, parts, *, size=11, space_after=8, space_before=0, justify=True):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(space_after)
    p.paragraph_format.space_before = Pt(space_before)
    p.paragraph_format.line_spacing = 1.15
    if justify:
        p.alignment = WD_ALIGN_PARAGRAPH.JUSTIFY
    for text, flags in parts:
        run = p.add_run(text)
        set_run_font(run, "Calibri", size, "b" in flags, "i" in flags)
    return p


def add_h(doc, text, level):
    p = doc.add_heading(text, level=level)
    for run in p.runs:
        set_run_font(run, "Calibri", 16 if level == 1 else 13, True, color=(28, 47, 68))
    p.paragraph_format.space_before = Pt(14 if level == 1 else 10)
    p.paragraph_format.space_after = Pt(6)
    return p


def add_caption(doc, text):
    return add_p(doc, text, size=10, italic=True, space_after=12, space_before=2)


def add_code(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(10)
    p.paragraph_format.line_spacing = 1.0
    p.paragraph_format.left_indent = Cm(0.4)
    shade(p, "F4F7F9")
    run = p.add_run(text)
    set_run_font(run, "Consolas", 9)
    return p


def add_picture(doc, path, width_cm):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(2)
    p.add_run().add_picture(str(path), width=Cm(width_cm))


def set_update_fields(doc):
    settings = doc.settings.element
    node = OxmlElement("w:updateFields")
    node.set(qn("w:val"), "true")
    settings.append(node)


def add_page_number(paragraph):
    run = paragraph.add_run()
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = " PAGE "
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    run._r.append(fld_begin)
    run._r.append(instr)
    run._r.append(fld_end)


def add_toc(doc):
    p = doc.add_paragraph()
    run = p.add_run()
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr = OxmlElement("w:instrText")
    instr.set(qn("xml:space"), "preserve")
    instr.text = r' TOC \o "1-2" \h \z \u '
    fld_sep = OxmlElement("w:fldChar")
    fld_sep.set(qn("w:fldCharType"), "separate")
    text = OxmlElement("w:t")
    text.text = "Right-click and update this field in Word to fill the contents."
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    r = run._r
    r.append(fld_begin)
    r.append(instr)
    r.append(fld_sep)
    r.append(text)
    r.append(fld_end)


def main():
    f1, f2, f3 = fig_monolith(), fig_classes(), fig_msa()
    doc = Document()
    section = doc.sections[0]
    section.page_width = Cm(21.0)
    section.page_height = Cm(29.7)
    section.left_margin = Cm(2.4)
    section.right_margin = Cm(2.4)
    section.top_margin = Cm(2.2)
    section.bottom_margin = Cm(2.2)
    section.header_distance = Cm(0.8)
    section.footer_distance = Cm(0.6)

    header = section.header.paragraphs[0]
    header.alignment = WD_ALIGN_PARAGRAPH.RIGHT
    r = header.add_run("CS6451  ·  Part 2  ·  Microservices architecture")
    set_run_font(r, "Calibri", 9, color=(90, 98, 108))
    footer = section.footer.paragraphs[0]
    footer.alignment = WD_ALIGN_PARAGRAPH.CENTER
    add_page_number(footer)
    for run in footer.runs:
        set_run_font(run, "Calibri", 9, color=(90, 98, 108))

    normal = doc.styles["Normal"]
    normal.font.name = "Calibri"
    normal.font.size = Pt(11)
    normal._element.rPr.rFonts.set(qn("w:eastAsia"), "Calibri")

    # Cover
    add_p(doc, "CS6451 Advanced Software Design", size=12, align="center", space_after=2, color=(90, 98, 108))
    add_p(doc, "Team-Based Assignment, Part 2", size=14, bold=True, align="center", space_after=2)
    add_p(doc, "Microservices architecture", size=14, align="center", space_after=16)
    add_p(doc, "Car Rental Management System", size=22, bold=True, align="center", space_after=2)
    add_p(doc, "KISS Solutions", size=14, align="center", space_after=18)
    for line in (
        "Jagruti Badgujar  26352893",
        "Snehal Patil  26197111",
        "Thomas Leavy  15151832",
        "Yuefeng Zhu  26101238",
    ):
        add_p(doc, line, size=12, align="center", space_after=2)
    add_p(doc, "University of Limerick", size=12, align="center", space_before=16, space_after=2)
    add_p(doc, "Autumn Semester 2026–2027", size=12, align="center", space_after=2)
    add_p(doc, "5 December 2026", size=12, align="center", space_after=12)

    doc.add_page_break()
    add_h(doc, "Contents", 1)
    add_toc(doc)
    doc.add_page_break()

    # 1
    add_h(doc, "1  The Part 1 monolith", 1)
    add_p(doc, "The Part 1 system is one Spring Boot process on Java 21, and the React site calls that process over HTTP /api. The rental rules stay on the server. Sign-in, fleet, eligibility, booking, pricing and payment all run in org.roam.rental, and a repository is the only class that talks to Cloudflare D1. Dragoni et al. (2017) define a monolith as an application whose modules cannot be executed independently. That definition fits this system, because the packages share one process and one database, so a single package cannot be started or released on its own.")
    add_p(doc, "Two use cases carry the customer path, and Figure 2 shows the classes on it. Reserve a vehicle runs inside BookingService.create. The method loads the customer, checks eligibility, prices the trip again and compares that total with the quote the customer saw, finds a free car, inserts the booking, and then places a €300 hold on the card. Close a returned car prices the extras in the booking package and then asks payment to settle. Fleet is not on that path. The vehicles table stores available, maintenance and retired, and the read in D1VehicleRepository calculates reserved and on rent from bookings. For example, a car is on rent when a booking for that unit is picked up, and it is reserved when a booking is reserved and the pickup is today. The fleet board refuses to write either of those two values. Figure 1 shows the single process.")
    add_picture(doc, f1, 15.5)
    add_caption(doc, "Figure 1. The Part 1 architecture. One site, one process, one database.")
    add_picture(doc, f2, 15.5)
    add_caption(doc, "Figure 2. Classes on the reserve path. BookingService calls customer, pricing, payment and the booking repository in the same process.")

    # 2
    add_h(doc, "2  From the monolith to microservices", 1)
    add_h(doc, "2.1  Properties of a microservice architecture", 2)
    add_p(doc, "Dragoni et al. (2017) define a microservice as a cohesive, independent process interacting via messages, and they define a microservice architecture as a distributed application in which every module is a microservice. They also outline that each service should have its own persistence, and that a service can be released on its own schedule. They state that independent release depends on automated delivery. Likewise, they state that the style brings problems inherited from distributed systems and from service-oriented architecture. Each of those points was checked against this system. The check is set out below, and a point is only kept where the code supports it.")
    add_p(doc, "The first point is cohesion, which means that a service implements one business capability. Pricing is one capability, because the eight rules run in one order, and a separate process for each rule would scatter one quote across the network. The staff fleet board is also one capability. It adds a car, reads a VIN, and moves a car among the statuses the car itself has. Reserved and on rent are not part of that capability. They are booking facts, and D1VehicleRepository calculates them when the car is read.")
    add_p(doc, "The second point is an independent process. The fleet service in this part listens on its own, and it keeps its own table, so a change to the staff board can be released without restarting rental. That meets the process part of the definition in Dragoni et al. (2017). It must be noted that it does not meet the architecture part. Customer, pricing, payment and booking are still modules of the original process. Dragoni et al. (2017) require every module to be a microservice before the system is a microservice architecture, and this report does not claim that the rest of that work has been done.")
    add_p(doc, "The third point is own data, and this is where the definition and the code pull apart. In Part 1, bookings, vehicles, customers, pricing rules and payments sit in one schema, and bookings carry foreign keys to customers, vehicles, classes, branches and protections. Dragoni et al. (2017) treat a shared store as the reason the modules cannot run independently, so the fleet service was given its own table. The cost is a second copy of the car. The fleet process can mark a car available while a booking still has it out, unless the caller says that the car is on rent. The monolith did not need that message, because the vehicle query could see the booking in the same statement. This is important, because the new message is only as true as the caller who sends it.")
    add_p(doc, "The fourth point is the message itself. A call that is a method call in Part 1 becomes a request that can time out. The reserve path places the €300 hold after the booking has been inserted. If that call moves to another process and the hold is declined, the booking remains. Dragoni et al. (2017) locate this kind of partial failure among the problems the style inherits from distributed systems. Fleet is not on that path. A lost reply from the staff board leaves the board stale, and it does not leave a customer with a booking and no car.")
    add_p(doc, "Fowler (2015) outlines a microservice premium, which is the cost of managing a suite of services. He writes that the premium slows a team and favours a monolith for a simpler application, and that an arbitrary system cannot be assumed to break apart, because most systems acquire too many dependencies between their modules. He also describes peeling services off the edges of a monolith, which can leave the monolith at the centre. This codebase is about one hundred Java types. The dependency that blocks a clean split of the whole fleet is the query that joins vehicles to bookings. The staff board is the edge that can be peeled, and the join stays in rental on purpose. On that account, the size of the code does not pay for five production processes. The peel is still worth making, because it shows which dependency is real.")

    add_h(doc, "2.2  The approach", 2)
    add_p(doc, "The decomposition follows Service Cutter (Gysel et al., 2016). They define service decomposition as identifying a set of services and assigning every nanoentity to exactly one of them. A nanoentity is data, an operation, or an artifact. A coupling criterion is a reason two nanoentities should or should not share a service. Sixteen criteria sit in four groups: cohesiveness, compatibility, constraints and communication. Communication is the technical cost of a remote call. They describe the catalogue as comprehensive, yet not complete. Coupling is taken from artifacts such as the domain model and the use cases, drawn as an undirected weighted graph, and clustered. The result is a candidate cut. They state that the method is there to support the architect’s decision. Most of their test scenarios produced an appropriate cut, and some did not.")
    add_p(doc, "The Service Cutter tool was not run. The criteria were applied by hand to the Part 1 model, the schema and the two use cases. The cut is a judgement that uses their catalogue. It is a candidate, in the sense they give that word.")
    add_p(doc, "Nanoentities were taken from the schema and from the classes that implement the two use cases. Table 1 assigns a short list. Each one goes to one service.")

    table = doc.add_table(rows=1, cols=4)
    table.style = "Table Grid"
    hdr = ("Nanoentity", "Kind", "Service", "Why it sits there")
    for i, h in enumerate(hdr):
        cell = table.rows[0].cells[i]
        cell.text = ""
        p = cell.paragraphs[0]
        run = p.add_run(h)
        set_run_font(run, "Calibri", 10, True)
    rows = [
        ("bookings.status, bookings.total", "Data", "Rental", "Written by the reserve use case"),
        ("Stored car status: available, maintenance, retired", "Data", "Fleet", "Staff lifecycle. Reserved and on rent stay derived in rental"),
        ("Quote lines", "Artifact", "Pricing", "Produced by the pipeline"),
        ("PricingRule.apply", "Operation", "Pricing", "One family of algorithms"),
        ("Licence expiry, block flag", "Data", "Customer", "Eligibility reads them and writes no booking"),
        ("A hold, charge or release", "Data", "Payment", "A card result, with its own consistency"),
    ]
    for row in rows:
        cells = table.add_row().cells
        for i, value in enumerate(row):
            cells[i].text = ""
            run = cells[i].paragraphs[0].add_run(value)
            set_run_font(run, "Calibri", 10)
    add_caption(doc, "Table 1. A sample of nanoentities. The full schema is larger. The rule is the same: one nanoentity, one service.")

    add_p(doc, "Cohesiveness keeps the reserve use case together where a remote call would fall in the middle of a write. Gysel et al. (2016) give the case of nanoentities that take part in one use case and belong in one service, so that the use case stays simple to run. findFreeUnit reads bookings and vehicles. The schema states that a stored car is available, in maintenance, or retired, and that reserved and on rent come from bookings. Those facts stay in the Rental service, with the catalog rows the reserve path reads: class, branch, protection and add-on. A remote call at that point is a communication cost, and the code takes the free car and then inserts, with no lock between the two.")
    add_p(doc, "Compatibility separates pricing, customer and payment. A season band changes when a manager publishes it. A booking state changes on reserve, checkout and return. A card hold can be declined when the booking row is already stored. Gysel et al. (2016) place divergent characteristics under compatibility: one service should contain nanoentities that can share a policy.")
    add_p(doc, "The eight pricing rules stay in one service. Their order is data, in pricing_rules.position. The communication criterion counts the cost of a remote call. A quote made of eight calls would pay that cost on every search.")
    add_p(doc, "The candidate cut is five services. Fleet is the one already running as its own process.")
    add_p(doc, "Rental owns bookings, booking add-ons, and the reference rows for branches, classes, protections and add-ons. It runs the booking states and the free-car check. The staff board is not part of that write.")
    add_p(doc, "Pricing owns pricing rules and season bands. It runs the pipeline. The caller passes the daily rate, the dates, the class, the protection, the add-ons, the loyalty tier and the driver’s age. Pricing then has no call back into Rental, and the graph has no cycle between them.")
    add_p(doc, "Customer owns the customer row and the four eligibility checks. It answers before Rental writes.")
    add_p(doc, "Payment owns the payment rows. It holds, charges and releases against a booking reference it is given.")
    add_p(doc, "Sign-in stays at the edge. The Part 1 package diagram has a cycle between auth and customer, and between auth and pricing, because those packages read the signed-in user. A token checked before the call removes that cycle. Cojocaru, Uta and Oprescu (2019) treat a cycle as a reason to put the services back into one. A fifth business service for sign-in would have rebuilt the cycle.")
    add_p(doc, "Fleet is its own process for the staff board, and it is not the process that decides a car is free. The stored status and the booking row answer different questions. Putting the check and the insert in different processes would keep the missing lock between them. The derived flags therefore stay in rental. Section 6 returns to what that split still gets wrong.")
    add_p(doc, "Catalog stays with booking. Almost every package reads it. A catalog process would be a hub of calls, and Gysel et al. (2016) count that hub as a communication cost. Pricing receives the values it needs in the request, so the two services do not share the table.")

    add_h(doc, "2.3  What the cut does to the two use cases", 2)
    add_p(doc, "On reserve, eligibility is a call to Customer, made before any insert. The re-price is a call to Pricing. The free-car check and the insert stay inside Rental. The €300 hold is a call to Payment after the insert. That is the order in BookingService.create. A declined hold leaves a stored booking. Inside one process this is already the case. Across a network, Rental has to release the car when Payment refuses. The cut adds no distributed transaction. A transaction across four processes would be another distributed-systems cost, which is the cost Dragoni et al. (2017) say the style inherits.")
    add_p(doc, "The same call exposes a defect in the price. quote uses the driver’s age. simulate, which create uses for the comparison, prices the driver as 30. A driver aged 21 to 24 can be shown a young-driver total and then refused with price_changed. With pricing in another process, that refusal is the message Rental receives. The cut leaves the defect in place and makes it a returned message.")
    add_p(doc, "On close, late return, fuel and damage are priced by the return charges in the booking package. Payment then settles and releases the hold. That pricing is a different operation from the quote pipeline, so it stays in Rental. If the extra charge is declined, the hold remains. That is the current result of settle. A remote settle has to return the refusal to Rental. close saves the return and then calls settle. The same order, across a process boundary, can record a closed booking whose charge did not succeed.")

    # 3
    add_h(doc, "3  Architecture of the microservices", 1)
    add_picture(doc, f3, 15.5)
    add_caption(doc, "Figure 3. Fleet is a separate process for the staff board. Rental still answers reserve and close, and still calls Customer, Pricing and Payment in the target cut. Pricing does not call back.")
    add_p(doc, "The React site calls Rental for a booking. Staff fleet calls go to the fleet process. Customer, Pricing and Payment are the calls Rental would make on the reserve and close paths. Fleet has its own table. The Part 1 database, with foreign keys from bookings to vehicles, is still where rental decides that a car is free. Dragoni et al. (2017) tie independence to separate persistence. Fleet meets that test for the staff board. The booking path does not meet it yet.")
    add_p(doc, "Rental can be released on its own for a change to booking state. A change to the message it sends to Pricing is a change to both processes. Fowler (2015) treats a cross-service change as the reason a boundary is expensive to move later. Pricing can be released on its own when a season band changes, provided the message stays the same. Customer can be released when an eligibility rule changes. Payment can be released when the card adapter changes. Those three releases are what the cut buys. Rental remains the large part of the system.")

    # 4
    add_h(doc, "4  Implementation excerpts", 1)
    add_p(doc, "Fleet is a separate process, with its own table. Customer, pricing and payment are still called inside the rental process. The first excerpts are the Part 1 reserve path, which those three services still have to take over. The last excerpt is the fleet rule that is already running outside rental. Lines that only prepare the trip are omitted.")
    add_p(doc, "The reserve sequence is the Rental boundary. Eligibility, the re-price, the free car and the hold are four steps in one method. In the cut, the first, the second and the last leave the process. The insert stays. The hold runs after the insert, so a refusal does not roll the booking back.", space_after=4)
    add_code(doc, "EligibilityResponse eligibility = customerService.checkEligibility(request.driver(), trip, user);\n"
                  "Quote fresh = pricing.simulate(new SimulateRequest(trip, request.classId(),\n"
                  "        request.protectionId(), request.addonIds(), customer.tier()));\n"
                  "Quote seen = pricing.findQuote(request.quoteId());\n"
                  "if (seen == null || seen.total().compareTo(fresh.total()) != 0) {\n"
                  "    throw new ApiException(HttpStatus.CONFLICT, \"price_changed\", message, null, fresh);\n"
                  "}\n"
                  "FreeUnit unit = bookings.findFreeUnit(trip.pickup(), request.classId(), trip.from(), trip.to());\n"
                  "bookings.insert(booking);\n"
                  "payments.hold(booking.ref());")
    add_caption(doc, "Excerpt 1. BookingService.create. From eligibility to the card hold.")
    add_p(doc, "Pricing’s published operation, for this cut, is simulate. The age passed into the pipeline is fixed at 30. quote computes the age from the driver. A Pricing service that keeps simulate will disagree with the quote the customer saw whenever the young-driver rule applies.", space_after=4)
    add_code(doc, "public Quote simulate(SimulateRequest request) {\n"
                  "    PricingContext ctx = new PricingContext(request.trip(), request.classId(),\n"
                  "            request.protectionId(), request.addonIds(), request.tier(), 30);\n"
                  "    RuleResult result = pipeline.run(plugins(), ctx);\n"
                  "    return buildQuote(request.trip(), result.lines(), result.newTotal());\n"
                  "}")
    add_caption(doc, "Excerpt 2. PricingService.simulate. The driver’s age is 30 for every call.")
    add_p(doc, "Payment’s hold assumes the booking already exists. Payment does not own the booking. It receives a reference. The result is a stored hold, or a refusal. Rental has to handle the refusal after its own insert.", space_after=4)
    add_code(doc, "/** Pre: the booking exists. Post: an approved HOLD is saved, or 409 payment_declined is thrown. */\n"
                  "public void hold(String ref) { ... }")
    add_caption(doc, "Excerpt 3. PaymentService.hold. The booking is a precondition, not a row this service owns.")
    add_p(doc, "Close has the same shape. The return is saved, and then the card is settled.", space_after=4)
    add_code(doc, "bookings.saveReturn(ref, closed.status(), request.returnedAt(), charges.chargeNow());\n"
                  "payments.settle(ref, charges.chargeNow());")
    add_caption(doc, "Excerpt 4. BookingService.close. The booking is stored as returned before the charge is attempted.")
    add_p(doc, "The fleet process keeps the same refusal, and it has to be told about a booking because it no longer joins that table.", space_after=4)
    add_code(doc, "if (\"reserved\".equals(target) || \"on_rent\".equals(target)) {\n"
                  "    throw FleetException.conflict(\n"
                  "            \"Reserved and on rent come from a booking, not the fleet board.\");\n"
                  "}\n"
                  "if (\"available\".equals(target) && \"on_rent\".equals(hold)) {\n"
                  "    throw FleetException.conflict(\n"
                  "            unit + \" is still on rent. Check it in through Bookings first.\");\n"
                  "}")
    add_caption(doc, "Excerpt 5. FleetBoard.changeStatus. The service stores available, maintenance and retired. The on-rent check is only as good as the bookingHold the caller sends.")

    # 5
    add_h(doc, "5  Quality of the microservices", 1)
    add_p(doc, "Cojocaru, Uta and Oprescu (2019) assess granularity, coupling and cohesion. Granularity compares size, by nanoentity count and by lines of code. Coupling compares outward calls and looks for cycles. Cohesion compares how entities and responsibilities are spread. They compare services with each other through the coefficient of variation, and they set no pass mark. A figure flags an outlier inside one system. Their tool was not run. The figures below use the same three attributes on a count made from the Part 1 code. The coefficient is calculated here as the standard deviation of the four sizes divided by their mean, with the standard deviation taken over those four values.")

    q = doc.add_table(rows=1, cols=4)
    q.style = "Table Grid"
    for i, h in enumerate(("Service", "Types", "Lines", "Outward calls on reserve")):
        cell = q.rows[0].cells[i]
        cell.text = ""
        run = cell.paragraphs[0].add_run(h)
        set_run_font(run, "Calibri", 10, True)
    data = [
        ("Rental (booking, booking state, catalog)", "26", "1,135", "3: customer, pricing, payment"),
        ("Pricing", "19", "730", "None back to Rental"),
        ("Customer, including eligibility", "16", "520", "None"),
        ("Payment, including interceptors and the card adapter", "15", "345", "None"),
        ("Fleet (staff board)", "10", "471", "None on the reserve path"),
    ]
    for row in data:
        cells = q.add_row().cells
        for i, value in enumerate(row):
            cells[i].text = ""
            run = cells[i].paragraphs[0].add_run(value)
            set_run_font(run, "Calibri", 10)
    add_caption(doc, "Table 2. Part 1 types and lines, grouped into the five services. A line is a non-blank line that is not a comment. Each Java file is counted once. The shared starting code in the application, auth and common packages is left out. Fleet’s own process is new code on top of the same rules, so the Part 1 count is the fair comparison.")

    add_p(doc, "The sizes were counted from the Part 1 code and then grouped into the five services. On type count the sizes are 26, 19, 16, 15 and 10. The mean is 17.2 and the coefficient of variation is 0.31. On lines the sizes are 1,135, 730, 520, 345 and 471. The mean is 640.2 and the coefficient of variation is 0.43. The coefficient is the standard deviation of those sizes divided by their mean. Rental is still the largest, because the free-car check and the catalogue stayed with the booking. Taking the staff board out of that count lowers the line coefficient from 0.61, which is the figure from when fleet was still inside rental. Cojocaru, Uta and Oprescu (2019) use the coefficient to flag an outlier inside one system. It must be noted that a lower coefficient does not show that the car stored by fleet and the car read by rental are the same car.")
    add_p(doc, "Coupling on the reserve path is unchanged by the fleet process. All three outward calls start in Rental. Fleet is not one of them. The other services answer and do not call onward. That graph has no cycle. The Part 1 package diagram does contain cycles, between auth and customer and between auth and pricing. Checking the session at the edge removes them. A cycle that remained would, on Cojocaru, Uta and Oprescu (2019), be a reason to merge the services in it.")
    add_p(doc, "Cohesion is clearer once the staff board is its own service. Fleet has add, VIN and stored status. Pricing has the pipeline. Customer has eligibility. Payment has the card. Rental still has the booking state and the reference data, because the free-car check reads both the booking and the catalogue. That mix stays until the check has a lock and the reference data has a copy each reader can hold.")
    add_p(doc, "A reading of a stored booking also calls simulate, to rebuild the price lines. That is a further call from Rental to Pricing, on the read path, so a booking screen depends on Pricing being up. These numbers do not show that a service would survive a lost response. Cojocaru, Uta and Oprescu (2019) assess a model. They do not run the reserve path.")

    # 6
    add_h(doc, "6  Evaluation of the approach", 1)
    add_p(doc, "Service Cutter was applied by hand, and the tool was not run. Gysel et al. (2016) outline that the method supports the architect rather than taking the decision. They describe the catalogue as comprehensive, but not complete, and they report that most of their test scenarios produced an appropriate cut while some did not.")
    add_p(doc, "What the method shows is that one package holds two use cases. Add, the VIN check and maintenance write the status the car itself has, while reserve writes a booking and only reads the car. Gysel et al. (2016) keep the nanoentities of one use case together, and they separate nanoentities that do not share a policy, so the staff board was taken out of rental and the free-car check was left in. BookingService.create still has no lock between findFreeUnit and insert.")
    add_p(doc, "What the method misses is a value that exists only in a query. Reserved and on rent are calculated in D1VehicleRepository from bookings, and nothing in the sixteen criteria scores that. The fleet service drops the query, so rental must pass a booking hold, and a hold that says the car is free will pass even when the car is still out. In the monolith both rows were read in the same statement. Fowler (2015) writes that moving a responsibility across a process boundary is harder than moving it inside a monolith. The clustering step was not run, and a hand scoring does not travel past a schema of this size. The staff board can be released on its own. The car it stores is not yet the car that rental is booking.")

    # 7
    add_h(doc, "7  Contributions", 1)
    add_p(doc, "Each person replaces this section with a paragraph on the Part 2 work they did. The lines below record only the Part 1 ownership that the cut is built on. They are a division to confirm, once the services exist.")
    add_p(doc, "Thomas Leavy built the fleet process: the staff board, its own table, and the rule that stored status is available, maintenance or retired. Reserved and on rent stay with rental. He wrote sections 1, 2.1 and 6.")
    add_p(doc, "Yuefeng Zhu owned catalog, pricing and customer, and shared booking. In this cut the eight pricing rules stay one service, and the caller passes the age and the rate in.")
    add_p(doc, "Jagruti Badgujar owned eligibility, booking state and payment, and shared booking. In this cut Customer answers before the insert, and Payment runs after it, which is the failure the evaluation keeps.")
    add_p(doc, "Snehal Patil shared booking and payment, and the diagrams. In this cut the reserve sequence and the close sequence are the Rental boundary drawn in Figure 3.")

    # 8
    add_h(doc, "8  Reflection", 1)
    add_p(doc, "Each person writes their own paragraph, in their own words: what they learned, what the work was worth, what worked, and what did not.")
    for name in ("Thomas Leavy", "Yuefeng Zhu", "Jagruti Badgujar", "Snehal Patil"):
        add_p(doc, name, bold=True, space_after=2)
        add_p(doc, "", space_after=10)

    # 9
    add_h(doc, "9  Generative AI prompts", 1)
    add_p(doc, "List the prompts actually used, under the person’s name and the tool. A prompt about a diagram, a decomposition or the code belongs here. A prompt that asks a tool to draft the report, or a reflection, does not.")

    # 10
    add_h(doc, "10  References", 1)
    refs = [
        "Cojocaru, M., Uta, A. and Oprescu, A. (2019) ‘MicroValid: a validation framework for automatically decomposed microservices’, 2019 IEEE International Conference on Cloud Computing Technology and Science (CloudCom), Sydney, pp. 78–86. https://doi.org/10.1109/CloudCom.2019.00023",
        "Dragoni, N., Giallorenzo, S., Lafuente, A.L., Mazzara, M., Montesi, F., Mustafin, R. and Safina, L. (2017) ‘Microservices: yesterday, today, and tomorrow’, in Mazzara, M. and Meyer, B. (eds) Present and ulterior software engineering. Cham: Springer. https://doi.org/10.1007/978-3-319-67425-4_12",
        "Fowler, M. (2015) Monolith first. Available at: https://martinfowler.com/bliki/MonolithFirst.html (Accessed: 5 December 2026).",
        "Gysel, M., Kölbener, L., Giersche, W. and Zimmermann, O. (2016) ‘Service Cutter: a systematic approach to service decomposition’, in Aiello, M., Johnsen, E.B., Dustdar, S. and Georgievski, I. (eds) Service-oriented and cloud computing. Lecture Notes in Computer Science, vol. 9846. Cham: Springer. https://doi.org/10.1007/978-3-319-44482-6_12",
    ]
    for ref in refs:
        p = add_p(doc, ref, size=11, space_after=8)
        p.paragraph_format.left_indent = Cm(1.0)
        p.paragraph_format.first_line_indent = Cm(-1.0)

    doc.add_page_break()
    add_h(doc, "Appendix  Guest lecture slides", 1)
    add_p(doc, "Insert the slides from the team’s guest lecture. Section 2 uses Service Cutter (Gysel et al., 2016). If the lecture was a different paper, section 2 is the section that changes, and this appendix has to match it.")

    set_update_fields(doc)
    doc.core_properties.title = "CS6451 Part 2 — Car Rental Management System"
    doc.core_properties.subject = "Microservices architecture"
    doc.core_properties.author = "Jagruti Badgujar, Snehal Patil, Thomas Leavy, Yuefeng Zhu"
    doc.save(OUT)
    print(OUT)


if __name__ == "__main__":
    main()
