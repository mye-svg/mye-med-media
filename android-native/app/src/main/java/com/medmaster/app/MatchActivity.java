package com.medmaster.app;

import android.os.Bundle;
import android.widget.LinearLayout;

/** A short, sourced starting point rather than an estimate of Match chances. */
public class MatchActivity extends BaseActivity {
    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Theme.apply(this);
        setContentView(R.layout.activity_screen);
        LinearLayout host = findViewById(R.id.host);
        Ui.header(this, S.t(this, "المعادلة الأمريكية", "USMLE pathway"),
                S.t(this, "متطلبات ومصادر رسمية", "requirements and official sources"), true);
        host.addView(Blocks.h2(this, "USMLE"));
        host.addView(Blocks.p(this, S.t(this,
                "Step 1 نتيجته نجاح أو رسوب. الحد الأدنى للنجاح في Step 2 CK هو 218 للامتحانات من 1 يوليو 2025. ده حد النجاح، مش توقع قبول في الـMatch.",
                "Step 1 is pass/fail. The Step 2 CK passing score is 218 for exams on or after July 1, 2025. This is a passing score, not a Match prediction.")));
        SourceButton.add(this, host, "USMLE · Examination results and scoring", "https://www.usmle.org/scores-transcripts/examination-results-and-scoring");
        host.addView(Blocks.p(this, S.t(this,
                "لو نجحت في خطوة، القاعدة إنك ما تقدرش تعيدها. راجع الاستثناءات في النشرة الرسمية.",
                "In general you cannot retake a Step you have passed. Check the official bulletin for exceptions.")));
        SourceButton.add(this, host, "USMLE · Eligibility and retakes", "https://www.usmle.org/bulletin-information/eligibility");
        host.addView(Blocks.h2(this, "ECFMG"));
        host.addView(Blocks.p(this, S.t(this,
                "OET Medicine جزء من متطلبات التواصل في الـPathways، لكنه مش كفاية لوحده. راجع المسار المناسب وشروط ومواعيد سنة تقديمك.",
                "OET Medicine is part of the Pathways communication requirement, but is not enough on its own. Check the applicable Pathway and deadlines for your cycle.")));
        SourceButton.add(this, host, "ECFMG · Certification Pathways", "https://ecfmg.org/certification-pathways/");
    }
}
