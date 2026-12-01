package com.campusflow.erp.util;

import com.campusflow.erp.entity.Examination;
import com.campusflow.erp.entity.Marks;
import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.Teacher;
import com.lowagie.text.*;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class PdfGeneratorUtil {

    private PdfGeneratorUtil() {}

    public static byte[] generateStudentMarksheet(Student student, Examination exam, List<Marks> marksList) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 40, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18, new Color(15, 23, 42));
            Font subtitleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, new Color(37, 99, 235));
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);

            Paragraph header = new Paragraph("CAMPUSFLOW ERP - OFFICIAL STATEMENT OF MARKS", titleFont);
            header.setAlignment(Element.ALIGN_CENTER);
            doc.add(header);

            Paragraph sub = new Paragraph(exam.getName() + " (" + exam.getAcademicYear() + ")", subtitleFont);
            sub.setAlignment(Element.ALIGN_CENTER);
            sub.setSpacingAfter(16);
            doc.add(sub);

            PdfPTable info = new PdfPTable(2);
            info.setWidthPercentage(100);
            info.setSpacingAfter(16);
            addInfoCell(info, "Student Name: " + student.getUser().getFullName(), boldFont);
            addInfoCell(info, "Roll Number: " + student.getRollNumber(), boldFont);
            addInfoCell(info, "Registration No: " + student.getRegistrationNumber(), bodyFont);
            addInfoCell(info, "Course: " + student.getCourse().getName(), bodyFont);
            addInfoCell(info, "Department: " + student.getDepartment().getName(), bodyFont);
            addInfoCell(info, "Semester / Section: " + student.getSemester().getName() + " / " + student.getSection().getName(), bodyFont);
            doc.add(info);

            PdfPTable table = new PdfPTable(new float[]{1.4f, 3.0f, 1.0f, 1.0f, 1.0f, 1.0f, 1.2f, 0.8f, 1.0f});
            table.setWidthPercentage(100);
            String[] cols = {"Code", "Subject", "Int", "Prac", "Assign", "Exam", "Total", "Grade", "Status"};
            for (String col : cols) {
                PdfPCell cell = new PdfPCell(new Phrase(col, headerFont));
                cell.setBackgroundColor(new Color(15, 23, 42));
                cell.setPadding(6);
                cell.setHorizontalAlignment(Element.ALIGN_CENTER);
                table.addCell(cell);
            }

            double grandTotal = 0;
            double grandMax = 0;
            boolean allPassed = true;
            for (Marks m : marksList) {
                table.addCell(new Phrase(m.getSubject().getCode(), bodyFont));
                table.addCell(new Phrase(m.getSubject().getName(), bodyFont));
                table.addCell(centerCell(String.valueOf(m.getInternalMarks()), bodyFont));
                table.addCell(centerCell(String.valueOf(m.getPracticalMarks()), bodyFont));
                table.addCell(centerCell(String.valueOf(m.getAssignmentMarks()), bodyFont));
                table.addCell(centerCell(String.valueOf(m.getExamMarks()), bodyFont));
                table.addCell(centerCell(m.getTotalMarks() + "/" + m.getMaxTotalMarks(), boldFont));
                table.addCell(centerCell(m.getGrade(), boldFont));
                table.addCell(centerCell(m.getResultStatus().name(), boldFont));
                grandTotal += m.getTotalMarks();
                grandMax += m.getMaxTotalMarks();
                if ("FAIL".equals(m.getResultStatus().name())) {
                    allPassed = false;
                }
            }
            doc.add(table);

            double overallPct = GradeCalculator.calculatePercentage(grandTotal, grandMax);
            Paragraph summary = new Paragraph(
                    String.format("\nGrand Total: %.1f / %.1f   |   Overall Percentage: %.1f%%   |   Final Result: %s\nGenerated on: %s",
                            grandTotal, grandMax, overallPct, allPassed ? "PASS" : "FAIL", LocalDate.now()),
                    boldFont);
            summary.setSpacingBefore(14);
            doc.add(summary);

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate marksheet PDF", e);
        }
    }

    public static byte[] generateSimpleTableReport(String title, List<String> headers, List<List<String>> rows) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4.rotate(), 28, 28, 32, 28);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15, new Color(15, 23, 42));
            Font headerFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);

            Paragraph heading = new Paragraph("CampusFlow ERP - " + title, titleFont);
            heading.setSpacingAfter(6);
            doc.add(heading);
            Paragraph meta = new Paragraph("Generated: " + LocalDate.now(), bodyFont);
            meta.setSpacingAfter(12);
            doc.add(meta);

            PdfPTable table = new PdfPTable(headers.size());
            table.setWidthPercentage(100);
            for (String h : headers) {
                PdfPCell c = new PdfPCell(new Phrase(h, headerFont));
                c.setBackgroundColor(new Color(37, 99, 235));
                c.setPadding(6);
                table.addCell(c);
            }
            for (List<String> row : rows) {
                for (String val : row) {
                    PdfPCell c = new PdfPCell(new Phrase(val != null ? val : "-", bodyFont));
                    c.setPadding(5);
                    table.addCell(c);
                }
            }
            doc.add(table);
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate PDF report", e);
        }
    }

    public static byte[] generateStudentIdCard(Student student, byte[] photoBytes) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Roll Number", safe(student.getRollNumber()));
        fields.put("Registration No", safe(student.getRegistrationNumber()));
        fields.put("Department", student.getDepartment() != null ? safe(student.getDepartment().getName()) : "-");
        fields.put("Academic Year", formatCourseDurationAcademicYear(student));
        fields.put("Phone", safe(student.getPhone()));

        String courseLine = student.getCourse() != null
                ? safe(student.getCourse().getCode()) + " | " + safe(student.getCourse().getName())
                : "-";

        return buildIdCardPdf(
                "STUDENT ID CARD",
                student.getUser().getFullName(),
                courseLine,
                student.getUser().getEmail(),
                student.getStatus() != null ? student.getStatus().name() : "ACTIVE",
                fields,
                photoBytes,
                new Color(30, 58, 138),
                new Color(2, 132, 199),
                new Color(239, 246, 255)
        );
    }

    public static byte[] generateTeacherIdCard(Teacher teacher, byte[] photoBytes) {
        Map<String, String> fields = new LinkedHashMap<>();
        fields.put("Employee ID", safe(teacher.getEmployeeId()));
        fields.put("Department", teacher.getDepartment() != null ? safe(teacher.getDepartment().getName()) : "-");
        fields.put("Qualification", safe(teacher.getQualification()));
        fields.put("Specialization", safe(teacher.getSpecialization()));
        fields.put("Phone", safe(teacher.getPhone()));

        String deptCode = teacher.getDepartment() != null ? safe(teacher.getDepartment().getCode()) : "FACULTY";
        String subTitle = safe(teacher.getDesignation()) + " | " + deptCode;

        return buildIdCardPdf(
                "FACULTY ID CARD",
                teacher.getUser().getFullName(),
                subTitle,
                teacher.getUser().getEmail(),
                teacher.getStatus() != null ? teacher.getStatus().name() : "ACTIVE",
                fields,
                photoBytes,
                new Color(15, 118, 110),
                new Color(13, 148, 136),
                new Color(240, 253, 250)
        );
    }

    private static String formatCourseDurationAcademicYear(Student student) {
        int duration = (student.getCourse() != null && student.getCourse().getDurationYears() > 0)
                ? student.getCourse().getDurationYears()
                : 4;
        Integer startYear = null;
        if (student.getAdmissionDate() != null) {
            startYear = student.getAdmissionDate().getYear();
        } else if (student.getAcademicYear() != null) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d{4})").matcher(student.getAcademicYear());
            if (m.find()) {
                startYear = Integer.parseInt(m.group(1));
            }
        }
        if (startYear == null) {
            startYear = LocalDate.now().getYear();
        }
        int endYear = startYear + duration;
        return startYear + "-" + endYear + " (" + duration + " Years)";
    }

    private static byte[] buildIdCardPdf(String badgeLabel,
                                         String fullName,
                                         String subTitle,
                                         String email,
                                         String status,
                                         Map<String, String> fields,
                                         byte[] photoBytes,
                                         Color headerPrimary,
                                         Color accentColor,
                                         Color softBg) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Rectangle cardSize = new Rectangle(460f, 290f);
            Document doc = new Document(cardSize, 12f, 12f, 12f, 12f);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font instFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.WHITE);
            Font instSubFont = FontFactory.getFont(FontFactory.HELVETICA, 7.5f, new Color(219, 234, 254));
            Font badgeFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font nameFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, new Color(15, 23, 42));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.5f, accentColor);
            Font keyFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.8f, new Color(100, 116, 139));
            Font valFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8.2f, new Color(15, 23, 42));
            Font footerFont = FontFactory.getFont(FontFactory.HELVETICA, 7.2f, new Color(71, 85, 105));
            Font avatarFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 28, headerPrimary);
            Font statusFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.2f, accentColor);

            PdfPTable outerCard = new PdfPTable(1);
            outerCard.setWidthPercentage(100);

            // Header Banner
            PdfPTable headerTbl = new PdfPTable(new float[]{3.2f, 1.4f});
            headerTbl.setWidthPercentage(100);
            PdfPCell brandCell = new PdfPCell();
            brandCell.setBackgroundColor(headerPrimary);
            brandCell.setBorder(Rectangle.NO_BORDER);
            brandCell.setPadding(8f);
            brandCell.setPaddingLeft(12f);
            Paragraph instTitle = new Paragraph("CAMPUSFLOW UNIVERSITY", instFont);
            instTitle.setLeading(14f);
            Paragraph instSub = new Paragraph("OFFICIAL INSTITUTIONAL IDENTITY CARD", instSubFont);
            instSub.setLeading(10f);
            brandCell.addElement(instTitle);
            brandCell.addElement(instSub);
            headerTbl.addCell(brandCell);

            PdfPCell badgeCell = new PdfPCell(new Phrase(badgeLabel, badgeFont));
            badgeCell.setBackgroundColor(accentColor);
            badgeCell.setBorder(Rectangle.NO_BORDER);
            badgeCell.setHorizontalAlignment(Element.ALIGN_CENTER);
            badgeCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            badgeCell.setPadding(6f);
            headerTbl.addCell(badgeCell);

            PdfPCell headerWrap = new PdfPCell(headerTbl);
            headerWrap.setBorder(Rectangle.BOX);
            headerWrap.setBorderColor(headerPrimary);
            headerWrap.setBorderWidth(1f);
            headerWrap.setPadding(0);
            outerCard.addCell(headerWrap);

            // Body Section: Photo + Details
            PdfPTable bodyTbl = new PdfPTable(new float[]{1.25f, 3.35f});
            bodyTbl.setWidthPercentage(100);

            PdfPTable photoBox = new PdfPTable(1);
            photoBox.setWidthPercentage(100);
            PdfPCell picCell;
            boolean embeddedImage = false;
            if (photoBytes != null && photoBytes.length > 0) {
                try {
                    Image img = Image.getInstance(photoBytes);
                    img.scaleToFit(76f, 92f);
                    picCell = new PdfPCell(img, false);
                    picCell.setFixedHeight(98f);
                    picCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                    picCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
                    embeddedImage = true;
                } catch (Exception ignored) {
                    picCell = null;
                }
            } else {
                picCell = null;
            }
            if (!embeddedImage) {
                String initial = (fullName != null && !fullName.isBlank())
                        ? fullName.trim().substring(0, 1).toUpperCase()
                        : "C";
                picCell = new PdfPCell(new Phrase(initial, avatarFont));
                picCell.setBackgroundColor(softBg);
                picCell.setFixedHeight(98f);
                picCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                picCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
            }
            picCell.setBorderColor(accentColor);
            picCell.setBorderWidth(1.2f);
            picCell.setPadding(4f);
            photoBox.addCell(picCell);

            PdfPCell statusTag = new PdfPCell(new Phrase("STATUS: " + status, statusFont));
            statusTag.setBackgroundColor(softBg);
            statusTag.setBorder(Rectangle.BOX);
            statusTag.setBorderColor(new Color(203, 213, 225));
            statusTag.setHorizontalAlignment(Element.ALIGN_CENTER);
            statusTag.setPadding(4f);
            photoBox.addCell(statusTag);

            PdfPCell leftCol = new PdfPCell(photoBox);
            leftCol.setBorder(Rectangle.NO_BORDER);
            leftCol.setPadding(10f);
            leftCol.setVerticalAlignment(Element.ALIGN_TOP);
            bodyTbl.addCell(leftCol);

            PdfPCell rightCol = new PdfPCell();
            rightCol.setBorder(Rectangle.NO_BORDER);
            rightCol.setPaddingTop(9f);
            rightCol.setPaddingBottom(6f);
            rightCol.setPaddingLeft(4f);
            rightCol.setPaddingRight(10f);

            Paragraph pName = new Paragraph(safe(fullName), nameFont);
            pName.setLeading(15f);
            rightCol.addElement(pName);

            Paragraph pSub = new Paragraph(safe(subTitle), subFont);
            pSub.setLeading(11f);
            pSub.setSpacingAfter(6f);
            rightCol.addElement(pSub);

            PdfPTable metaTbl = new PdfPTable(new float[]{1.25f, 2.25f});
            metaTbl.setWidthPercentage(100);
            for (Map.Entry<String, String> entry : fields.entrySet()) {
                PdfPCell kCell = new PdfPCell(new Phrase(entry.getKey(), keyFont));
                kCell.setBorder(Rectangle.BOTTOM);
                kCell.setBorderColor(new Color(226, 232, 240));
                kCell.setPaddingTop(3f);
                kCell.setPaddingBottom(3f);
                kCell.setPaddingLeft(0f);
                metaTbl.addCell(kCell);

                PdfPCell vCell = new PdfPCell(new Phrase(entry.getValue(), valFont));
                vCell.setBorder(Rectangle.BOTTOM);
                vCell.setBorderColor(new Color(226, 232, 240));
                vCell.setPaddingTop(3f);
                vCell.setPaddingBottom(3f);
                vCell.setPaddingLeft(4f);
                metaTbl.addCell(vCell);
            }
            rightCol.addElement(metaTbl);
            bodyTbl.addCell(rightCol);

            PdfPCell bodyWrap = new PdfPCell(bodyTbl);
            bodyWrap.setBorder(Rectangle.LEFT | Rectangle.RIGHT);
            bodyWrap.setBorderColor(new Color(203, 213, 225));
            bodyWrap.setBorderWidth(1f);
            bodyWrap.setPadding(0);
            outerCard.addCell(bodyWrap);

            // Footer Strip
            PdfPTable footerTbl = new PdfPTable(new float[]{2.8f, 1.8f});
            footerTbl.setWidthPercentage(100);
            PdfPCell fLeft = new PdfPCell(new Phrase("Issued: " + LocalDate.now() + "  |  " + safe(email), footerFont));
            fLeft.setBackgroundColor(softBg);
            fLeft.setBorder(Rectangle.NO_BORDER);
            fLeft.setPadding(6f);
            fLeft.setPaddingLeft(10f);
            footerTbl.addCell(fLeft);

            PdfPCell fRight = new PdfPCell(new Phrase("Authorized Signatory | Registrar", FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.2f, headerPrimary)));
            fRight.setBackgroundColor(softBg);
            fRight.setBorder(Rectangle.NO_BORDER);
            fRight.setHorizontalAlignment(Element.ALIGN_RIGHT);
            fRight.setPadding(6f);
            fRight.setPaddingRight(10f);
            footerTbl.addCell(fRight);

            PdfPCell footerWrap = new PdfPCell(footerTbl);
            footerWrap.setBorder(Rectangle.BOX);
            footerWrap.setBorderColor(new Color(203, 213, 225));
            footerWrap.setBorderWidth(1f);
            footerWrap.setPadding(0);
            outerCard.addCell(footerWrap);

            doc.add(outerCard);
            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to generate ID card PDF", e);
        }
    }

    private static String safe(String val) {
        return (val == null || val.isBlank()) ? "-" : val.trim();
    }

    private static void addInfoCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(4);
        table.addCell(cell);
    }

    private static PdfPCell centerCell(String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_CENTER);
        cell.setPadding(5);
        return cell;
    }
}
