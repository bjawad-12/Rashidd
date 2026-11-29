const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_researcher_1";
const BOB_UID = "bob_researcher_2";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function validProjectPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "النظام القانوني للعقود الذكية في القانون التونسي والفقه المالكي",
    titleStatus: "TEMPORARY",
    degreeLevel: "MASTER",
    discipline: "COMPARATIVE",
    subDiscipline: "القانون الخاص والفقه المالكي",
    legalSystemOrMadhhab: "القانون التونسي والمذهب المالكي",
    university: "جامعة الزيتونة",
    researchTopic: "تحليل مقارنة تكوين العقد الذكي وآثاره",
    initialProblematic: "إلى أي مدى تستوعب القواعد العامة للالتزامات في القانون التونسي وأحكام الفقه المالكي العقود الذكية؟",
    primaryMethodology: "المنهج المقارن",
    secondaryMethodologies: ["المنهج التحليلي", "المنهج الاستقرائي"],
    language: "ARABIC_FRENCH",
    status: "PLANNING",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user cannot read or write researcher profile or projects", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );
});

test("Researcher can create, read, and update own profile and projects", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "الباحث أحمد بن يوسف",
      university: "جامعة تونس المنار",
      college: "كلية الحقوق والعلوم السياسية",
      degreeLevel: "MASTER",
      discipline: "LAW",
      researchLanguage: "ARABIC_FRENCH",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .update({
        titleStatus: "FINAL",
        status: "WRITING",
        updatedAt: new Date(Date.now() - 500),
      })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's project and subcollections", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID));
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .update({ title: "اختراق", updatedAt: new Date(Date.now() - 500) })
  );
});

test("Shadow update, @DocumentId 'id' injection, future timestamps, and immutable field mutation are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );

  // Reject @DocumentId 'id' inside payload
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_2")
      .set(validProjectPayload(ALICE_UID, { id: "proj_2" }))
  );

  // Reject ghost/shadow field
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_3")
      .set(validProjectPayload(ALICE_UID, { isVerified: true }))
  );

  // Reject tampered future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_4")
      .set(validProjectPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject createdAt mutation on update
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .update({
        createdAt: new Date(Date.now() - 100),
        updatedAt: new Date(Date.now() - 100),
      })
  );
});

test("Project subcollections (outline, sections, revisions, sources, notes, guides, ai_logs) enforce parent existence and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Orphaned subcollection write without parent project must fail
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj")
      .collection("outline_nodes")
      .doc("node_1")
      .set({
        userId: ALICE_UID,
        projectId: "missing_proj",
        level: "CHAPTER",
        title: "الفصل الأول",
        orderIndex: 0,
        status: "PLANNED",
        createdAt: now,
        updatedAt: now,
      })
  );

  // Create parent project
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_1")
      .set(validProjectPayload(ALICE_UID))
  );

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_1");

  // Outline node
  await assertSucceeds(
    projRef.collection("outline_nodes").doc("node_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      level: "CHAPTER",
      title: "الفصل الأول: الإطار المفاهيمي",
      orderIndex: 0,
      status: "PLANNED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Document section
  await assertSucceeds(
    projRef.collection("sections").doc("sec_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      outlineNodeId: "node_1",
      title: "المبحث الأول: ماهية العقد الذكي",
      content: "يُعرَّف العقد الذكي (Smart Contract) بأنه برنامج معلوماتي...",
      wordCount: 9,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Immutable revision entry
  await assertSucceeds(
    projRef.collection("revisions").doc("rev_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      sectionId: "sec_1",
      sectionTitle: "المبحث الأول: ماهية العقد الذكي",
      previousContent: "",
      newContent: "يُعرَّف العقد الذكي (Smart Contract) بأنه برنامج معلوماتي...",
      actionType: "MANUAL",
      changeReason: "حفظ أولي للمبحث",
      createdAt: now,
    })
  );

  // Revision entry cannot be updated
  await assertFails(
    projRef.collection("revisions").doc("rev_1").update({
      changeReason: "تعديل السجل",
    })
  );

  // Source, supervisor note, university guide rule, ai log
  await assertSucceeds(
    projRef.collection("sources").doc("src_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      sourceType: "LEGISLATION",
      title: "مجلة الالتزامات والعقود التونسية",
      author: "الرائد الرسمي للجمهورية التونسية",
      legalStatus: "نافذ ومحيّن",
      verifiedByResearcher: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    projRef.collection("supervisor_notes").doc("note_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      targetSectionTitle: "المبحث الأول",
      noteText: "يرجى التمييز بدقة بين الإيجاب الإلكتروني والعقد الذكي",
      noteType: "METHODOLOGY_FIX",
      status: "NEW",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    projRef.collection("university_guides").doc("guide_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      guideName: "دليل إعداد رسائل الماجستير",
      issuingBody: "كلية الحقوق",
      pageNumber: "14",
      ruleCategory: "FORMATTING",
      ruleText: "تُكتب الهوامش السفلية بخط حجم 12 وتُرقّم آلياً لكل صفحة.",
      clarityLevel: "CLEAR",
      confirmedByResearcher: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    projRef.collection("ai_logs").doc("log_1").set({
      userId: ALICE_UID,
      projectId: "proj_1",
      sectionId: "sec_1",
      assistanceMode: "EDITORIAL_ASSIST",
      taskLabel: "مراجعة لغوية ومنهجية",
      originalText: "النص الأصلي",
      suggestedText: "النص المقترح",
      rationale: "تحسين الربط المنطقي دون تغيير الدلالة",
      decision: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Researcher can record decision on AI log
  await assertSucceeds(
    projRef.collection("ai_logs").doc("log_1").update({
      decision: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Rejects invalid elements in secondaryMethodologies at index 2 and above while allowing 6 valid entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_sec_ok")
      .set(
        validProjectPayload(ALICE_UID, {
          secondaryMethodologies: [
            "المنهج التحليلي",
            "المنهج الاستقرائي",
            "المنهج التاريخي",
            "المنهج الوصفي",
            "المنهج الأصولي",
            "المنهج المقاصدي",
          ],
        })
      )
  );

  // Invalid non-string at index 2
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_sec_bad_type")
      .set(
        validProjectPayload(ALICE_UID, {
          secondaryMethodologies: ["المنهج التحليلي", "المنهج الاستقرائي", 42],
        })
      )
  );

  // Overlong string (>120 chars) at index 3
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_sec_too_long")
      .set(
        validProjectPayload(ALICE_UID, {
          secondaryMethodologies: [
            "المنهج التحليلي",
            "المنهج الاستقرائي",
            "المنهج التاريخي",
            "أ".repeat(121),
          ],
        })
      )
  );

  // Empty string at index 2
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_sec_empty")
      .set(
        validProjectPayload(ALICE_UID, {
          secondaryMethodologies: ["المنهج التحليلي", "المنهج الاستقرائي", ""],
        })
      )
  );
});

test("University guides and nested rules subcollection enforce ownership, schema validation, and parent guide existence", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_guides");

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Reject orphaned rule when parent guide document does not exist
  await assertFails(
    projRef
      .collection("university_guides")
      .doc("missing_guide")
      .collection("rules")
      .doc("rule_orphan")
      .set({
        userId: ALICE_UID,
        projectId: "proj_guides",
        guideId: "missing_guide",
        guideTitle: "دليل مفقود",
        issuingInstitution: "الجامعة",
        ruleText: "حجم خط المتن 14",
        category: "FONTS",
        sourcePage: 1,
        sourceExcerpt: "يكون خط المتن بحجم 14.",
        confidence: "HIGH",
        researcherApproval: "PENDING",
        manualEntry: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  const guideRef = projRef.collection("university_guides").doc("guide_univ_1");
  await assertSucceeds(
    guideRef.set({
      userId: ALICE_UID,
      projectId: "proj_guides",
      guideId: "guide_univ_1",
      title: "دليل إعداد الأطروحات",
      issuingInstitution: "جامعة تونس المنار",
      guideScope: "UNIVERSITY",
      versionOrDate: "2025",
      mimeType: "application/pdf",
      originalFileName: "guide.pdf",
      pageCount: 12,
      localFilePath: "/data/user/0/com.aistudio.rasheed.qkmzpw/files/guides/guide_univ_1/original.pdf",
      extractionStatus: "EXTRACTED",
      statusMessage: "تم استخراج النص بنجاح",
      extractedText: "[صفحة 1]\nيُكتب المتن بخط 14.",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update guide processing state
  await assertSucceeds(
    guideRef.update({
      extractionStatus: "REVIEWING",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid nested rule creation
  const ruleRef = guideRef.collection("rules").doc("rule_font_1");
  await assertSucceeds(
    ruleRef.set({
      userId: ALICE_UID,
      projectId: "proj_guides",
      guideId: "guide_univ_1",
      guideTitle: "دليل إعداد الأطروحات",
      issuingInstitution: "جامعة تونس المنار",
      versionOrDate: "2025",
      ruleText: "يُكتب المتن بخط بحجم 14.",
      category: "FONTS",
      sourcePage: 1,
      sourceExcerpt: "يُكتب المتن بخط 14.",
      confidence: "HIGH",
      researcherApproval: "PENDING",
      manualEntry: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Researcher approves & edits ruleText
  await assertSucceeds(
    ruleRef.update({
      ruleText: "يُكتب متن الرسالة بخط بحجم 14 نقطة.",
      researcherApproval: "APPROVED",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Reject invalid category or approval status
  await assertFails(
    guideRef.collection("rules").doc("rule_bad_cat").set({
      userId: ALICE_UID,
      projectId: "proj_guides",
      guideId: "guide_univ_1",
      guideTitle: "دليل إعداد الأطروحات",
      issuingInstitution: "جامعة تونس المنار",
      ruleText: "قاعدة",
      category: "INVALID_CATEGORY",
      sourcePage: 1,
      sourceExcerpt: "نص",
      confidence: "MEDIUM",
      researcherApproval: "PENDING",
      manualEntry: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject @DocumentId 'id' injection
  await assertFails(
    guideRef.collection("rules").doc("rule_bad_id").set({
      id: "rule_bad_id",
      userId: ALICE_UID,
      projectId: "proj_guides",
      guideId: "guide_univ_1",
      guideTitle: "دليل إعداد الأطروحات",
      issuingInstitution: "جامعة تونس المنار",
      ruleText: "قاعدة",
      category: "FONTS",
      sourcePage: 1,
      sourceExcerpt: "نص",
      confidence: "HIGH",
      researcherApproval: "PENDING",
      manualEntry: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user isolation on nested rules
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_guides")
      .collection("university_guides")
      .doc("guide_univ_1")
      .collection("rules")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_guides")
      .collection("university_guides")
      .doc("guide_univ_1")
      .collection("rules")
      .doc("rule_font_1")
      .update({
        researcherApproval: "REJECTED",
        updatedAt: new Date(Date.now() - 300),
      })
  );
});
