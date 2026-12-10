package com.medmaster.app;

import java.util.Locale;

/** One clinical calculator: the fields it asks for and the formula behind them. */
final class Calc {

    interface F { String run(double[] v); }

    final String name, sub;
    final String[] labels, hints;
    final F f;

    Calc(String name, String sub, String[] labels, String[] hints, F f) {
        this.name = name;
        this.sub = sub;
        this.labels = labels;
        this.hints = hints;
        this.f = f;
    }

    static String n(double v, int decimals) {
        return String.format(Locale.US, "%." + decimals + "f", v);
    }

    static Calc[] all() {
        return new Calc[]{
            new Calc("BMI — كتلة الجسم", "وزن كجم ÷ مربع الطول بالمتر", new String[]{"الوزن (كجم)", "الطول (سم)"}, new String[]{"70", "175"}, new F() {
                @Override public String run(double[] v) {
                    double b = v[0] / Math.pow(v[1] / 100.0, 2);
                    String cat = b < 18.5 ? "نقص وزن" : b < 25 ? "طبيعي" : b < 30 ? "زيادة وزن" : b < 35 ? "سمنة ١" : b < 40 ? "سمنة ٢" : "سمنة ٣";
                    return n(b, 1) + " kg/m²  ·  " + cat;
                }
            }),
            new Calc("BSA — مساحة الجسم", "Mosteller: √(طول × وزن ÷ 3600)", new String[]{"الوزن (كجم)", "الطول (سم)"}, new String[]{"70", "175"}, new F() {
                @Override public String run(double[] v) {
                    return n(Math.sqrt(v[0] * v[1] / 3600.0), 2) + " m²";
                }
            }),
            new Calc("الوزن المثالي", "Devine — يحتاج الطول والجنس (1 ذكر، 2 أنثى)", new String[]{"الطول (سم)", "الجنس 1/2"}, new String[]{"175", "1"}, new F() {
                @Override public String run(double[] v) {
                    double inches = v[0] / 2.54;
                    double base = v[1] == 2 ? 45.5 : 50;
                    double kg = base + 2.3 * Math.max(0, inches - 60);
                    return n(kg, 1) + " kg";
                }
            }),
            new Calc("eGFR (CKD-EPI 2021)", "الكرياتينين والسن والجنس (1 ذكر، 2 أنثى)", new String[]{"الكرياتينين (mg/dL)", "السن", "الجنس 1/2"}, new String[]{"1.0", "40", "1"}, new F() {
                @Override public String run(double[] v) {
                    double scr = v[0], age = v[1];
                    boolean female = v[2] == 2;
                    double k = female ? 0.7 : 0.9;
                    double a = female ? -0.241 : -0.302;
                    double e = 142 * Math.pow(Math.min(scr / k, 1), a) * Math.pow(Math.max(scr / k, 1), -1.200)
                            * Math.pow(0.9938, age) * (female ? 1.012 : 1);
                    String stage = e >= 90 ? "G1" : e >= 60 ? "G2" : e >= 45 ? "G3a" : e >= 30 ? "G3b" : e >= 15 ? "G4" : "G5";
                    return n(e, 0) + " mL/min/1.73m²  ·  " + stage;
                }
            }),
            new Calc("Cockcroft-Gault", "تصفية الكرياتينين التقديرية", new String[]{"السن", "الوزن (كجم)", "الكرياتينين (mg/dL)", "الجنس 1/2"}, new String[]{"60", "70", "1.2", "1"}, new F() {
                @Override public String run(double[] v) {
                    double cr = (140 - v[0]) * v[1] / (72 * v[2]) * (v[3] == 2 ? 0.85 : 1);
                    return n(cr, 1) + " mL/min";
                }
            }),
            new Calc("GCS — جلاسجو", "فتح العين 1-4 · الكلام 1-5 · الحركة 1-6", new String[]{"العين", "الكلام", "الحركة"}, new String[]{"4", "5", "6"}, new F() {
                @Override public String run(double[] v) {
                    double t = v[0] + v[1] + v[2];
                    String sev = t <= 8 ? "إصابة شديدة" : t <= 12 ? "متوسطة" : "خفيفة";
                    return n(t, 0) + " / 15  ·  " + sev;
                }
            }),
            new Calc("CHA₂DS₂-VASc", "كل عامل بـ1 (السن 75+ والجلطة بـ2، الأنثى 1)", new String[]{"قصور قلب 0/1", "ضغط 0/1", "سن 65-74 0/1", "سن 75+ 0/2", "سكر 0/1", "جلطة سابقة 0/2", "أوعية 0/1", "أنثى 0/1"}, new String[]{"0", "1", "0", "0", "0", "0", "0", "1"}, new F() {
                @Override public String run(double[] v) {
                    double s = 0;
                    for (int i = 0; i < v.length; i++) s += v[i];
                    String r = s >= 2 ? "مضاد تخثر موصى به" : s == 1 ? "فكّر في مضاد التخثر" : "مفيش داعي";
                    return n(s, 0) + "  ·  " + r;
                }
            }),
            new Calc("Anion gap", "Na − (Cl + HCO₃)", new String[]{"Na", "Cl", "HCO₃"}, new String[]{"140", "104", "24"}, new F() {
                @Override public String run(double[] v) {
                    return n(v[0] - (v[1] + v[2]), 1) + " mmol/L";
                }
            }),
            new Calc("الصوديوم المصحح", "Na + 1.6 × (جلوكوز − 100) ÷ 100", new String[]{"Na", "الجلوكوز"}, new String[]{"130", "600"}, new F() {
                @Override public String run(double[] v) {
                    return n(v[0] + 1.6 * (v[1] - 100) / 100, 1) + " mmol/L";
                }
            }),
            new Calc("Osmolality", "2Na + جلوكوز/18 + يوريا/2.8", new String[]{"Na", "الجلوكوز", "اليوريا (BUN)"}, new String[]{"140", "90", "14"}, new F() {
                @Override public String run(double[] v) {
                    return n(2 * v[0] + v[1] / 18.0 + v[2] / 2.8, 0) + " mOsm/kg";
                }
            }),
            new Calc("LDL (Friedewald)", "TC − HDL − TG/5", new String[]{"الكوليسترول الكلي", "HDL", "الدهون الثلاثية"}, new String[]{"200", "45", "150"}, new F() {
                @Override public String run(double[] v) {
                    double l = v[0] - v[1] - v[2] / 5.0;
                    String r = l < 100 ? "مثالي" : l < 130 ? "قريب من الهدف" : l < 160 ? "مرتفع قليلًا" : "مرتفع";
                    return n(l, 0) + " mg/dL  ·  " + r + (v[2] > 400 ? "  (TG>400: المعادلة غير دقيقة)" : "");
                }
            }),
            new Calc("سوائل الصيانة", "Holliday-Segar: 4-2-1 ml/kg/ساعة", new String[]{"الوزن (كجم)"}, new String[]{"20"}, new F() {
                @Override public String run(double[] v) {
                    double w = v[0], ml;
                    if (w <= 10) ml = 4 * w;
                    else if (w <= 20) ml = 40 + 2 * (w - 10);
                    else ml = 60 + (w - 20);
                    return n(ml, 0) + " mL/ساعة  ·  " + n(ml * 24 / 1000.0, 1) + " L/يوم";
                }
            }),
            new Calc("جرعة الطفل", "الجرعة بالكجم × الوزن", new String[]{"الوزن (كجم)", "الجرعة (mg/kg)"}, new String[]{"20", "15"}, new F() {
                @Override public String run(double[] v) {
                    return n(v[0] * v[1], 1) + " mg لكل جرعة (راجع الحد الأقصى في المراجع)";
                }
            }),
            new Calc("QTc (Bazett)", "QT ÷ √RR", new String[]{"QT (ms)", "معدل النبض"}, new String[]{"400", "75"}, new F() {
                @Override public String run(double[] v) {
                    double rr = 60.0 / v[1];
                    double qtc = v[0] / Math.sqrt(rr);
                    return n(qtc, 0) + " ms  ·  " + (qtc > 500 ? "خطر تورساد مرتفع" : qtc > 450 ? "ممدد" : "طبيعي");
                }
            }),
            new Calc("FENa", "الصوديوم والكرياتينين في البول والدم", new String[]{"Na بول", "Cr بول", "Na دم", "Cr دم"}, new String[]{"40", "100", "140", "1.0"}, new F() {
                @Override public String run(double[] v) {
                    double f = v[0] * v[3] / (v[2] * v[1]) * 100;
                    return n(f, 2) + "%  ·  " + (f < 1 ? "قبل كلوي" : "كلوي/بعد كلوي");
                }
            })
        };
    }
}
