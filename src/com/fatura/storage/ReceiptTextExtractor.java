package com.fatura.storage;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Inflater;

/**
 * Extracts text from dropped PDF invoices (raw streams + FlateDecode Inflater)
 * or PNG/JPG images using built-in Windows 10/11 Windows.Media.Ocr.OcrEngine.
 */
public final class ReceiptTextExtractor {
    private ReceiptTextExtractor() {}

    public static String extractText(File file) {
        if (file == null || !file.exists()) return "";
        String lower = file.getName().toLowerCase(Locale.ROOT);
        if (lower.endsWith(".pdf")) {
            return extractPdfText(file);
        } else if (lower.endsWith(".xml")) {
            return extractXmlInvoiceText(file);
        } else if (lower.endsWith(".html") || lower.endsWith(".htm")) {
            return extractHtmlInvoiceText(file);
        } else if (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return extractImageOcrText(file);
        }
        return "";
    }

    /**
     * Parses Turkish GİB UBL-TR XML e-Invoice tags (e.g. PayableAmount, PaymentDueDate, IssueDate,
     * Supplier PartyName, InvoicedQuantity in KWH/MTQ) cleanly using zero external dependencies.
     */
    public static String extractXmlInvoiceText(File xmlFile) {
        try {
            String raw = new String(Files.readAllBytes(xmlFile.toPath()), StandardCharsets.UTF_8);
            StringBuilder out = new StringBuilder();
            appendXmlTagValue(raw, "RegistrationName", out, "");
            appendXmlTagValue(raw, "Name", out, "");
            appendXmlTagValue(raw, "IssueDate", out, "Tarih: ");
            appendXmlTagValue(raw, "PaymentDueDate", out, "Son Ödeme Tarihi: ");
            appendXmlTagValue(raw, "PayableAmount", out, "Tutar: ", " TL");
            appendXmlQuantityTag(raw, out);
            appendXmlTagValue(raw, "Note", out, "");
            if (out.length() > 8) {
                return out.toString().replaceAll("\\s+", " ").trim();
            }
            // Fallback strip all tags
            return raw.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static void appendXmlTagValue(String xml, String localTagName, StringBuilder out, String prefix) {
        appendXmlTagValue(xml, localTagName, out, prefix, "");
    }

    private static void appendXmlTagValue(String xml, String localTagName, StringBuilder out, String prefix, String suffix) {
        Pattern p = Pattern.compile("<(?:[a-zA-Z0-9_-]+:)?" + Pattern.quote(localTagName) + "\\b[^>]*>([^<]+)</(?:[a-zA-Z0-9_-]+:)?" + Pattern.quote(localTagName) + ">", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        int hits = 0;
        while (m.find() && hits < 3) {
            String v = m.group(1).trim();
            if (!v.isEmpty()) {
                out.append(prefix).append(v).append(suffix).append(' ');
                hits++;
            }
        }
    }

    private static void appendXmlQuantityTag(String xml, StringBuilder out) {
        Pattern p = Pattern.compile("<(?:[a-zA-Z0-9_-]+:)?InvoicedQuantity\\b([^>]*)>([^<]+)</", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        if (m.find()) {
            String attrs = m.group(1).toUpperCase(Locale.ROOT);
            String qty = m.group(2).trim();
            String unit = attrs.contains("KWH") ? " kWh" : (attrs.contains("MTQ") || attrs.contains("M3") ? " m3" : "");
            if (!qty.isEmpty()) {
                out.append(qty).append(unit).append(' ');
            }
        }
    }

    public static String extractHtmlInvoiceText(File htmlFile) {
        try {
            String raw = new String(Files.readAllBytes(htmlFile.toPath()), StandardCharsets.UTF_8);
            String stripped = raw.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", " ")
                    .replaceAll("<[^>]+>", " ")
                    .replace("&nbsp;", " ")
                    .replace("&#8378;", "₺")
                    .replace("&amp;", "&");
            return stripped.replaceAll("\\s+", " ").trim();
        } catch (Throwable ignored) {
            return "";
        }
    }

    public static String extractPdfText(File pdfFile) {
        StringBuilder collected = new StringBuilder();
        try {
            byte[] rawBytes = Files.readAllBytes(pdfFile.toPath());
            String latin = new String(rawBytes, StandardCharsets.ISO_8859_1);

            // 1. Direct PDF literal text operators: (Some text) Tj / TJ
            appendPdfParenthesizedStrings(latin, collected);

            // 2. Decompress FlateDecode streams with java.util.zip.Inflater
            int searchIdx = 0;
            while (searchIdx < latin.length()) {
                int streamPos = latin.indexOf("stream", searchIdx);
                if (streamPos < 0) break;

                int dataStart = streamPos + 6;
                if (dataStart < latin.length() && latin.charAt(dataStart) == '\r') dataStart++;
                if (dataStart < latin.length() && latin.charAt(dataStart) == '\n') dataStart++;

                int endStream = latin.indexOf("endstream", dataStart);
                if (endStream < 0) break;

                String dictWindow = latin.substring(Math.max(0, streamPos - 260), streamPos);
                if (dictWindow.contains("FlateDecode")) {
                    int len = endStream - dataStart;
                    if (len > 4 && len < 4 * 1024 * 1024) {
                        byte[] compressed = new byte[len];
                        System.arraycopy(rawBytes, dataStart, compressed, 0, len);
                        String decompressed = inflateToString(compressed);
                        if (!decompressed.isEmpty()) {
                            appendPdfParenthesizedStrings(decompressed, collected);
                            if (collected.length() < 6000) {
                                // Also grab readable plain ASCII/UTF-8 tokens if text wasn't inside ()
                                Matcher m = Pattern.compile("[\\p{L}0-9.,:/₺$€%-]{3,}").matcher(decompressed);
                                while (m.find() && collected.length() < 8000) {
                                    collected.append(m.group()).append(' ');
                                }
                            }
                        }
                    }
                }
                searchIdx = endStream + 9;
            }
        } catch (Throwable ignored) {}
        return collected.toString().replaceAll("\\s+", " ").trim();
    }

    private static void appendPdfParenthesizedStrings(String src, StringBuilder out) {
        Matcher m = Pattern.compile("\\(([^()\\\\]{2,180})\\)").matcher(src);
        while (m.find() && out.length() < 8000) {
            String token = m.group(1).trim();
            if (token.chars().anyMatch(ch -> Character.isLetterOrDigit(ch))) {
                out.append(token).append(' ');
            }
        }
    }

    private static String inflateToString(byte[] data) {
        Inflater inflater = new Inflater();
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            inflater.setInput(data);
            byte[] buf = new byte[4096];
            while (!inflater.finished() && !inflater.needsInput()) {
                int count = inflater.inflate(buf);
                if (count == 0) break;
                baos.write(buf, 0, count);
                if (baos.size() > 2 * 1024 * 1024) break;
            }
            return new String(baos.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        } finally {
            inflater.end();
        }
    }

    private static String extractImageOcrText(File imgFile) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (!os.contains("win")) return "";
        try {
            String escapedPath = imgFile.getAbsolutePath().replace("'", "''");
            String psScript = ""
                    + "[Console]::OutputEncoding = [System.Text.Encoding]::UTF8; "
                    + "Add-Type -AssemblyName System.Runtime.WindowsRuntime; "
                    + "$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]; "
                    + "Function Await($WinRtTask, $ResultType) { $netTask = $asTask.MakeGenericMethod($ResultType).Invoke($null, @($WinRtTask)); $netTask.Wait(-1) | Out-Null; $netTask.Result }; "
                    + "[Windows.Storage.StorageFile,Windows.Storage,ContentType=WindowsRuntime] | Out-Null; "
                    + "[Windows.Media.Ocr.OcrEngine,Windows.Foundation,ContentType=WindowsRuntime] | Out-Null; "
                    + "[Windows.Graphics.Imaging.BitmapDecoder,Windows.Foundation,ContentType=WindowsRuntime] | Out-Null; "
                    + "$sf = Await ([Windows.Storage.StorageFile]::GetFileFromPathAsync('" + escapedPath + "')) ([Windows.Storage.StorageFile]); "
                    + "$stream = Await ($sf.OpenAsync([Windows.Storage.FileAccessMode]::Read)) ([Windows.Storage.Streams.IRandomAccessStream]); "
                    + "$dec = Await ([Windows.Graphics.Imaging.BitmapDecoder]::CreateAsync($stream)) ([Windows.Graphics.Imaging.BitmapDecoder]); "
                    + "$bmp = Await ($dec.GetSoftwareBitmapAsync()) ([Windows.Graphics.Imaging.SoftwareBitmap]); "
                    + "$eng = [Windows.Media.Ocr.OcrEngine]::TryCreateFromUserProfileLanguages(); "
                    + "if ($eng -ne $null) { $res = Await ($eng.RecognizeAsync($bmp)) ([Windows.Media.Ocr.OcrResult]); Write-Output $res.Text }";

            ProcessBuilder pb = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command", psScript);
            pb.redirectErrorStream(true);
            Process p = pb.start();
            boolean finished = p.waitFor(6, TimeUnit.SECONDS);
            if (!finished) {
                p.destroyForcibly();
                return "";
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder out = new StringBuilder();
                String line;
                while ((line = br.readLine()) != null) {
                    out.append(line).append('\n');
                }
                return out.toString().trim();
            }
        } catch (Throwable ignored) {
            return "";
        }
    }
}
