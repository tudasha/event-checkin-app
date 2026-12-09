// Exports the attendee list to a PDF (A4 landscape).
//
// - Fonts: a Noto Sans subset is embedded, because jsPDF's built-in fonts cannot render
//   Romanian diacritics (ă, ș, ț) — names would come out garbled. See assets/fonts/OFL-NotoSans.txt.
// - Saving: inside the Android app (Capacitor) a browser-style download does nothing, so the
//   PDF is written to the app's cache folder and handed to the Android share sheet (save to
//   Files/Drive, send by email, etc.). In a normal browser it is downloaded directly.
//
// This module is loaded on demand (dynamic import) so jsPDF is not part of the startup bundle.

import { jsPDF } from 'jspdf';
import { autoTable } from 'jspdf-autotable';
import { Capacitor } from '@capacitor/core';
import { Filesystem, Directory } from '@capacitor/filesystem';
import { Share } from '@capacitor/share';
import notoRegular from '../assets/fonts/NotoSans-Regular-latin.ttf?inline';
import notoBold from '../assets/fonts/NotoSans-Bold-latin.ttf?inline';

const FONT = 'NotoSans';
const ORANGE = [245, 150, 86]; // brand --primary, hsl(24, 89%, 65%)
const DARK = [18, 18, 22];

const base64Of = (dataUrl) => dataUrl.slice(dataUrl.indexOf(',') + 1);

const registerFonts = (doc) => {
  doc.addFileToVFS('NotoSans-Regular.ttf', base64Of(notoRegular));
  doc.addFont('NotoSans-Regular.ttf', FONT, 'normal');
  doc.addFileToVFS('NotoSans-Bold.ttf', base64Of(notoBold));
  doc.addFont('NotoSans-Bold.ttf', FONT, 'bold');
  doc.setFont(FONT, 'normal');
};

const yesNo = (value) => (value ? 'Yes' : 'No');

const hasDietaryNote = (a) => {
  const d = (a.dietaryRestrictions || '').trim();
  return d !== '' && d.toLowerCase() !== 'none';
};

// Parental consent only matters for minors.
const parentalConsent = (a) => (a.isOver18 ? 'N/A' : yesNo(a.hasParentalConsent));

const formatDateTime = (value) => {
  if (!value) return '';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return '';
  const pad = (n) => String(n).padStart(2, '0');
  return `${pad(d.getDate())}.${pad(d.getMonth() + 1)}.${d.getFullYear()} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
};

const fileStamp = (d) => {
  const pad = (n) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}_${pad(d.getHours())}${pad(d.getMinutes())}`;
};

export const buildAttendeesPdf = (attendees) => {
  const doc = new jsPDF({ orientation: 'landscape', unit: 'mm', format: 'a4' });
  registerFonts(doc);

  const now = new Date();
  const sorted = [...attendees].sort((a, b) => (a.fullName || '').localeCompare(b.fullName || '', 'ro', { numeric: true }));
  const checkedIn = attendees.filter((a) => a.hasCheckedIn).length;
  const paid = attendees.filter((a) => a.hasPaid).length;
  const minors = attendees.filter((a) => !a.isOver18).length;
  const dietary = attendees.filter(hasDietaryNote).length;

  // Header
  doc.setFont(FONT, 'bold');
  doc.setFontSize(18);
  doc.setTextColor(...DARK);
  doc.text('Oradea Music Lab — Attendees', 14, 16);
  doc.setFont(FONT, 'normal');
  doc.setFontSize(10);
  doc.setTextColor(90, 90, 100);
  doc.text(`Exported ${formatDateTime(now)}`, 14, 22);
  doc.text(
    `Registered: ${attendees.length}   ·   Checked in: ${checkedIn}   ·   Paid: ${paid}   ·   Under 18: ${minors}   ·   Dietary notes: ${dietary}`,
    14,
    28,
  );

  autoTable(doc, {
    startY: 33,
    head: [[
      '#', 'Name', 'Age', 'Email', 'Paid', 'Checked in', 'Dietary restrictions',
      'Media consent', 'Over 18', 'Parental consent', 'Heard about us', 'Registered at',
    ]],
    body: sorted.map((a, i) => [
      i + 1,
      a.fullName || '',
      a.age ?? '',
      a.email || '',
      yesNo(a.hasPaid),
      yesNo(a.hasCheckedIn),
      hasDietaryNote(a) ? a.dietaryRestrictions.trim() : '—',
      yesNo(a.mediaConsent),
      yesNo(a.isOver18),
      parentalConsent(a),
      a.referralSource || '',
      formatDateTime(a.timestamp),
    ]),
    styles: { font: FONT, fontSize: 8, cellPadding: 1.6, overflow: 'linebreak', textColor: DARK },
    headStyles: { font: FONT, fontStyle: 'bold', fillColor: ORANGE, textColor: DARK },
    alternateRowStyles: { fillColor: [250, 247, 242] },
    columnStyles: {
      0: { cellWidth: 8, halign: 'right' },
      1: { cellWidth: 38 },
      2: { cellWidth: 10, halign: 'center' },
      3: { cellWidth: 48 },
      4: { cellWidth: 12, halign: 'center' },
      5: { cellWidth: 16, halign: 'center' },
      6: { cellWidth: 36 },
      7: { cellWidth: 16, halign: 'center' },
      8: { cellWidth: 13, halign: 'center' },
      9: { cellWidth: 18, halign: 'center' },
      10: { cellWidth: 24 },
      11: { cellWidth: 'auto' },
    },
    // Same highlights as the on-screen list: dietary notes yellow, checked-in green.
    didParseCell: (data) => {
      if (data.section !== 'body') return;
      const a = sorted[data.row.index];
      if (hasDietaryNote(a)) data.cell.styles.fillColor = [255, 240, 179];
      else if (a.hasCheckedIn) data.cell.styles.fillColor = [214, 245, 214];
      if (data.column.index === 9 && !a.isOver18 && !a.hasParentalConsent) {
        data.cell.styles.textColor = [200, 30, 30];
        data.cell.styles.fontStyle = 'bold';
      }
    },
    didDrawPage: () => {
      const pageHeight = doc.internal.pageSize.getHeight();
      const pageWidth = doc.internal.pageSize.getWidth();
      doc.setFont(FONT, 'normal');
      doc.setFontSize(7.5);
      doc.setTextColor(120, 120, 130);
      doc.text(
        'CONFIDENTIAL — contains personal data, including of minors. Do not share outside the OML team; delete when no longer needed (GDPR).',
        14,
        pageHeight - 7,
      );
      doc.text(`Page ${doc.getCurrentPageInfo().pageNumber}`, pageWidth - 14, pageHeight - 7, { align: 'right' });
    },
    margin: { left: 14, right: 14, bottom: 14 },
  });

  return { doc, fileName: `OML_attendees_${fileStamp(now)}.pdf` };
};

/** Builds the PDF and saves (browser) or shares (Android app) it. */
export const exportAttendeesPdf = async (attendees) => {
  const { doc, fileName } = buildAttendeesPdf(attendees);

  if (!Capacitor.isNativePlatform()) {
    doc.save(fileName);
    return;
  }

  const data = base64Of(doc.output('datauristring'));
  const { uri } = await Filesystem.writeFile({ path: fileName, data, directory: Directory.Cache });
  await Share.share({ title: fileName, files: [uri], dialogTitle: 'Save or send the attendee PDF' });
};
