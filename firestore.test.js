import { createRequire } from "node:module";
import { test, before, after, beforeEach } from "node:test";
import fs from "node:fs";

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");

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

test("Prompt 2 Research Sources Library (Path A + Path B + nested pages) enforces schema, immutability, and ownership", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_sources");

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Reject orphaned source page when parent source doc does not exist
  await assertFails(
    projRef
      .collection("sources")
      .doc("missing_src")
      .collection("pages")
      .doc("1")
      .set({
        userId: ALICE_UID,
        projectId: "proj_sources",
        sourceId: "missing_src",
        pageNumber: 1,
        text: "نص يتيم",
        isOcr: false,
        extractionMethod: "PDFBox",
        createdAt: now,
      })
  );

  // Path A: UPLOADED_FILE SourceRecord
  const uploadedRef = projRef.collection("sources").doc("src_upload_1");
  await assertSucceeds(
    uploadedRef.set({
      userId: ALICE_UID,
      projectId: "proj_sources",
      sourceId: "src_upload_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "GENERAL_REFERENCE",
      author: "ابن رشد الحفيد",
      title: "بداية المجتهد ونهاية المقتصد",
      publisher: "دار الحديث",
      publicationYear: "2004",
      pageCount: 2,
      sourceType: "FIQH_USUL",
      language: "العربية",
      verificationStatus: "partially_verified",
      originalFilePath: "/data/user/0/com.aistudio.rasheed.qkmzpw/files/sources/src_upload_1/original.pdf",
      originalFileName: "bidaya.pdf",
      mimeType: "application/pdf",
      fileHash: "abc123def456",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: ["الفقه المالكي"],
      tags: ["العقود", "البيوع"],
      fieldOrigins: {
        title: "AUTO_EXTRACTED",
        author: "AUTO_EXTRACTED",
      },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Path A nested SourcePage
  await assertSucceeds(
    uploadedRef.collection("pages").doc("1").set({
      userId: ALICE_UID,
      projectId: "proj_sources",
      sourceId: "src_upload_1",
      pageNumber: 1,
      text: "كتاب البيوع: أركان البيع وشروط الصحة.",
      isOcr: false,
      extractionMethod: "استخراج نصي مباشر عبر PDFBox",
      createdAt: now,
    })
  );

  // Valid SourceRecord update (editing notes, collections, role, fieldOrigins)
  await assertSucceeds(
    uploadedRef.update({
      sourceRole: "PRIMARY_SOURCE",
      readingNotes: "مرجع تأسيسي في الفقه المقارن",
      collections: ["الفقه المالكي", "أصول الفقه"],
      fieldOrigins: {
        title: "AUTO_EXTRACTED",
        author: "RESEARCHER_EDITED",
      },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable discoveryMethod mutation on update
  await assertFails(
    uploadedRef.update({
      discoveryMethod: "MANUAL_ENTRY",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Path B: MANUAL_ENTRY SourceRecord
  const manualRef = projRef.collection("sources").doc("src_manual_1");
  await assertSucceeds(
    manualRef.set({
      userId: ALICE_UID,
      projectId: "proj_sources",
      sourceId: "src_manual_1",
      discoveryMethod: "MANUAL_ENTRY",
      sourceRole: "PREVIOUS_STUDY",
      author: "د. محمد الزين",
      title: "النظرية العامة للالتزامات: العقد",
      publisher: "مطبعة الوفاء",
      publicationPlace: "تونس",
      publicationYear: "2018",
      edition: "3",
      pageCount: 410,
      sourceType: "LEGAL_BOOK",
      language: "العربية",
      verificationStatus: "verified",
      sourceUrl: "https://example.edu/book/123",
      manualExcerpt: "يقوم العقد على تراضي المتعاقدين على العناصر الأساسية.",
      manualExcerptPage: 45,
      extractionStatus: "not_applicable",
      hasOcrPages: false,
      collections: ["القانون المدني"],
      tags: ["التراضي"],
      readingNotes: "مرجع أساسي للمبحث الأول.",
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject invalid sourceRole
  await assertFails(
    projRef.collection("sources").doc("src_bad_role").set({
      userId: ALICE_UID,
      projectId: "proj_sources",
      sourceId: "src_bad_role",
      discoveryMethod: "MANUAL_ENTRY",
      sourceRole: "UNKNOWN_ROLE",
      author: "مؤلف",
      title: "عنوان",
      pageCount: 0,
      sourceType: "OTHER",
      language: "العربية",
      verificationStatus: "unverified",
      extractionStatus: "not_applicable",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject cross-user read on nested source pages
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("proj_sources")
      .collection("sources")
      .doc("src_upload_1")
      .collection("pages")
      .get()
  );
});

test("Prompt 3 Footnotes create, read, content update, and section footnoteAnchors update succeed for owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_fn_1");

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const secRef = projRef.collection("sections").doc("sec_fn_1");
  await assertSucceeds(
    secRef.set({
      userId: ALICE_UID,
      projectId: "proj_fn_1",
      title: "المبحث الأول",
      content: "نص قانوني[[fn:fn_1]] ومناقشة فقهية.",
      wordCount: 5,
      footnoteAnchors: [
        { footnoteId: "fn_1", paragraphIndex: 0, charOffset: 10, orderIndex: 0 },
      ],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update section with re-parsed footnoteAnchors
  await assertSucceeds(
    secRef.update({
      content: "نص قانوني[[fn:fn_1]] ومناقشة فقهية[[fn:fn_2]].",
      wordCount: 5,
      footnoteAnchors: [
        { footnoteId: "fn_1", paragraphIndex: 0, charOffset: 10, orderIndex: 0 },
        { footnoteId: "fn_2", paragraphIndex: 0, charOffset: 34, orderIndex: 1 },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const fnRef = projRef.collection("footnotes").doc("fn_1");
  await assertSucceeds(
    fnRef.set({
      userId: ALICE_UID,
      projectId: "proj_fn_1",
      footnoteId: "fn_1",
      sectionId: "sec_fn_1",
      anchorPosition: { paragraphIndex: 0, charOffset: 10, orderIndex: 0 },
      renumberVersion: 1,
      footnoteText: "انظر تفصيل المسألة في نظرية العقد",
      sourceId: "src_1",
      citedPage: 45,
      citationFormat: "FOOTNOTE_CLASSIC",
      isManualUnverified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(fnRef.get());
  await assertSucceeds(projRef.collection("footnotes").get());

  // Content update without touching anchorPosition/renumberVersion succeeds
  await assertSucceeds(
    fnRef.update({
      footnoteText: "انظر تفصيل المسألة مع المقارنة",
      citedPage: 47,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Prompt 3 Cross-user isolation and schema checks block unauthorized access to footnotes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_fn_2");

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const fnRef = projRef.collection("footnotes").doc("fn_alice_1");
  await assertSucceeds(
    fnRef.set({
      userId: ALICE_UID,
      projectId: "proj_fn_2",
      footnoteId: "fn_alice_1",
      sectionId: "sec_1",
      anchorPosition: { paragraphIndex: 0, charOffset: 5, orderIndex: 0 },
      renumberVersion: 1,
      footnoteText: "هامش خاص بالباحث",
      isManualUnverified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Orphaned footnote for nonexistent project fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj")
      .collection("footnotes")
      .doc("fn_orphan")
      .set({
        userId: ALICE_UID,
        projectId: "missing_proj",
        footnoteId: "fn_orphan",
        sectionId: "sec_1",
        anchorPosition: { paragraphIndex: 0, charOffset: 0, orderIndex: 0 },
        renumberVersion: 1,
        footnoteText: "يتيم",
        isManualUnverified: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Bob cannot read, list, create, update, or delete Alice's footnotes
  const bobAliceProj = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_fn_2");

  await assertFails(bobAliceProj.collection("footnotes").doc("fn_alice_1").get());
  await assertFails(bobAliceProj.collection("footnotes").get());
  await assertFails(
    bobAliceProj.collection("footnotes").doc("fn_bob_inject").set({
      userId: ALICE_UID,
      projectId: "proj_fn_2",
      footnoteId: "fn_bob_inject",
      sectionId: "sec_1",
      anchorPosition: { paragraphIndex: 0, charOffset: 0, orderIndex: 0 },
      renumberVersion: 1,
      footnoteText: "حقن غير مصرح",
      isManualUnverified: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobAliceProj.collection("footnotes").doc("fn_alice_1").update({
      footnoteText: "تعديل غير مصرح",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobAliceProj.collection("footnotes").doc("fn_alice_1").delete());
});

test("Prompt 3 Footnotes enforce anchorPosition immutability unless updated via renumber flow", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_fn_3");

  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const fnRef = projRef.collection("footnotes").doc("fn_renum_1");
  await assertSucceeds(
    fnRef.set({
      userId: ALICE_UID,
      projectId: "proj_fn_3",
      footnoteId: "fn_renum_1",
      sectionId: "sec_1",
      anchorPosition: { paragraphIndex: 0, charOffset: 12, orderIndex: 0 },
      renumberVersion: 1,
      footnoteText: "هامش أول",
      sourceId: "src_1",
      citedPage: 10,
      isManualUnverified: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Silent mutation of anchorPosition without incrementing renumberVersion MUST FAIL
  await assertFails(
    fnRef.update({
      anchorPosition: { paragraphIndex: 1, charOffset: 40, orderIndex: 1 },
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Skipping renumberVersion (1 -> 3) MUST FAIL
  await assertFails(
    fnRef.update({
      anchorPosition: { paragraphIndex: 1, charOffset: 40, orderIndex: 1 },
      renumberVersion: 3,
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // Immutable sectionId mutation MUST FAIL
  await assertFails(
    fnRef.update({
      sectionId: "sec_other",
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // Legitimate renumber flow (renumberVersion: existing + 1 = 2) SUCCEEDS
  await assertSucceeds(
    fnRef.update({
      anchorPosition: { paragraphIndex: 1, charOffset: 40, orderIndex: 1 },
      renumberVersion: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Prompt 4 Passages and RetrievalSession creation, reading, ownership, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_rag_1");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const srcRef = projRef.collection("sources").doc("src_rag_1");
  await assertSucceeds(
    srcRef.set({
      userId: ALICE_UID,
      projectId: "proj_rag_1",
      sourceId: "src_rag_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "ابن قدامة",
      title: "المغني",
      pageCount: 3,
      sourceType: "FIQH_USUL",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Orphaned passage without parent source must FAIL
  await assertFails(
    projRef
      .collection("sources")
      .doc("missing_src")
      .collection("passages")
      .doc("psg_orphan")
      .set({
        passageId: "psg_orphan",
        userId: ALICE_UID,
        projectId: "proj_rag_1",
        sourceId: "missing_src",
        documentTitle: "مفقود",
        pageNumber: 1,
        startOffset: 0,
        endOffset: 20,
        text: "نص يتيم",
        keywords: ["نص", "يتيم"],
        documentType: "FIQH_USUL",
        sourceRole: "PRIMARY_SOURCE",
        author: "مجهول",
        language: "العربية",
        researchDomain: "ISLAMIC",
        verificationStatus: "verified",
        versionNumber: 1,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Owner creates & reads passage
  const psgRef = srcRef.collection("passages").doc("psg_det_001");
  await assertSucceeds(
    psgRef.set({
      passageId: "psg_det_001",
      userId: ALICE_UID,
      projectId: "proj_rag_1",
      sourceId: "src_rag_1",
      documentTitle: "المغني",
      pageNumber: 2,
      startOffset: 0,
      endOffset: 55,
      sectionHeading: "باب الشروط في البيع",
      text: "يشترط لصحة البيع التراضي بين المتعاقدين وانتفاء الغرر.",
      keywords: ["يشترط", "لصحه", "البيع", "التراضي", "المتعاقدين", "الغرر"],
      documentType: "FIQH_USUL",
      sourceRole: "PRIMARY_SOURCE",
      author: "ابن قدامة",
      publicationYear: "1997",
      language: "العربية",
      researchDomain: "ISLAMIC",
      verificationStatus: "verified",
      versionNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(psgRef.get());
  await assertSucceeds(srcRef.collection("passages").get());

  // Owner creates traceable RetrievalSession
  const sessRef = projRef.collection("retrieval_sessions").doc("sess_1");
  await assertSucceeds(
    sessRef.set({
      sessionId: "sess_1",
      userId: ALICE_UID,
      projectId: "proj_rag_1",
      researchQuestion: "ما شروط صحة البيع؟",
      searchBackend: "KEYWORD",
      retrievedPassageIds: ["psg_det_001"],
      acceptedPassageIds: ["psg_det_001"],
      rejectedPassageIds: [],
      geminiResponse: "يشترط لصحة البيع التراضي وانتفاء الغرر.",
      quotations: [
        {
          passageId: "psg_det_001",
          sourceId: "src_rag_1",
          documentTitle: "المغني",
          pageNumber: 2,
          excerpt: "يشترط لصحة البيع التراضي بين المتعاقدين وانتفاء الغرر.",
        },
      ],
      geminiClaims: [
        {
          claimText: "التراضي شرط أساسي لصحة عقد البيع.",
          passageIds: ["psg_det_001"],
          confidence: "HIGH",
        },
      ],
      hasSufficientEvidence: true,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(sessRef.get());

  // Cross-user isolation: Bob cannot read or write Alice's passages or retrieval_sessions
  const bobAliceProj = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_rag_1");

  await assertFails(
    bobAliceProj.collection("sources").doc("src_rag_1").collection("passages").doc("psg_det_001").get()
  );
  await assertFails(
    bobAliceProj.collection("sources").doc("src_rag_1").collection("passages").get()
  );
  await assertFails(
    bobAliceProj.collection("retrieval_sessions").doc("sess_1").get()
  );
  await assertFails(
    bobAliceProj.collection("retrieval_sessions").get()
  );
});

test("Prompt 4 Re-indexing creates append-only passages_history entries without deleting originals and blocks update/delete on history", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_rag_hist");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const srcRef = projRef.collection("sources").doc("src_hist_1");
  await assertSucceeds(
    srcRef.set({
      userId: ALICE_UID,
      projectId: "proj_rag_hist",
      sourceId: "src_hist_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "GENERAL_REFERENCE",
      author: "د. السنهوري",
      title: "الوسيط في شرح القانون المدني",
      pageCount: 2,
      sourceType: "LEGAL_BOOK",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Version 1 passage
  const psgRef = srcRef.collection("passages").doc("psg_hist_001");
  await assertSucceeds(
    psgRef.set({
      passageId: "psg_hist_001",
      userId: ALICE_UID,
      projectId: "proj_rag_hist",
      sourceId: "src_hist_1",
      documentTitle: "الوسيط في شرح القانون المدني",
      pageNumber: 1,
      startOffset: 0,
      endOffset: 42,
      text: "العقد شريعة المتعاقدين فلا يجوز نقضه.",
      keywords: ["العقد", "شريعه", "المتعاقدين"],
      documentType: "LEGAL_BOOK",
      sourceRole: "GENERAL_REFERENCE",
      author: "د. السنهوري",
      language: "العربية",
      researchDomain: "LEGAL",
      verificationStatus: "verified",
      versionNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Archive Version 1 into passages_history (append-only) before updating to Version 2
  const histRef = srcRef.collection("passages_history").doc("hist_psg_hist_001_v1");
  await assertSucceeds(
    histRef.set({
      historyId: "hist_psg_hist_001_v1",
      userId: ALICE_UID,
      projectId: "proj_rag_hist",
      sourceId: "src_hist_1",
      passageId: "psg_hist_001",
      versionNumber: 1,
      documentTitle: "الوسيط في شرح القانون المدني",
      pageNumber: 1,
      startOffset: 0,
      endOffset: 42,
      text: "العقد شريعة المتعاقدين فلا يجوز نقضه.",
      keywords: ["العقد", "شريعه", "المتعاقدين"],
      archivedReason: "reindexed",
      archivedAt: now,
    })
  );

  // Update active passage to Version 2 while history remains intact
  await assertSucceeds(
    psgRef.update({
      text: "العقد شريعة المتعاقدين فلا يجوز نقضه ولا تعديله إلا باتفاق الطرفين.",
      keywords: ["العقد", "شريعه", "المتعاقدين", "تعديله"],
      versionNumber: 2,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Verify both history entry and updated passage exist
  const histSnap = await assertSucceeds(histRef.get());
  const psgSnap = await assertSucceeds(psgRef.get());
  if (!histSnap.exists || !psgSnap.exists) {
    throw new Error("Expected both archived passage history and updated passage to exist.");
  }

  // Append-only enforcement: update and delete on passages_history MUST FAIL
  await assertFails(histRef.update({ archivedReason: "tampered" }));
  await assertFails(histRef.delete());
});

test("Prompt 5 SourceRecord legalSourceClass persists, supports query by class, and rejects non-legal sourceType classification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_law_cls");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Create legal SourceRecord with OFFICIAL_LEGISLATION
  const legRef = projRef.collection("sources").doc("src_law_1");
  await assertSucceeds(
    legRef.set({
      userId: ALICE_UID,
      projectId: "proj_law_cls",
      sourceId: "src_law_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "الجمهورية التونسية",
      title: "مجلة الالتزامات والعقود",
      pageCount: 10,
      sourceType: "LEGISLATION",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      legalSourceClass: "OFFICIAL_LEGISLATION",
      legalSourceClassConfirmed: true,
      temporalStatus: "IN_FORCE",
      temporalStatusSource: "manual",
      temporalStatusConfirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Create second judicial SourceRecord with JUDICIAL_DECISION_COURT_OF_CASSATION
  const judRef = projRef.collection("sources").doc("src_jud_1");
  await assertSucceeds(
    judRef.set({
      userId: ALICE_UID,
      projectId: "proj_law_cls",
      sourceId: "src_jud_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "محكمة التعقيب التونسية",
      title: "قرار تعقيبي مدني عدد 14520",
      pageCount: 4,
      sourceType: "JUDICIAL_DECISION",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      legalSourceClass: "JUDICIAL_DECISION_COURT_OF_CASSATION",
      legalSourceClassConfirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Query sources filtered by legalSourceClass
  const qSnap = await assertSucceeds(
    projRef
      .collection("sources")
      .where("legalSourceClass", "==", "OFFICIAL_LEGISLATION")
      .get()
  );
  if (qSnap.size !== 1 || qSnap.docs[0].id !== "src_law_1") {
    throw new Error(`Expected 1 OFFICIAL_LEGISLATION doc, got ${qSnap.size}`);
  }

  // 4. Reject legalSourceClass on non-legal sourceType (e.g. FIQH_USUL)
  await assertFails(
    projRef.collection("sources").doc("src_islamic_reject").set({
      userId: ALICE_UID,
      projectId: "proj_law_cls",
      sourceId: "src_islamic_reject",
      discoveryMethod: "MANUAL_ENTRY",
      sourceRole: "GENERAL_REFERENCE",
      author: "مؤلف",
      title: "كتاب فقهي",
      pageCount: 1,
      sourceType: "FIQH_USUL",
      language: "العربية",
      verificationStatus: "unverified",
      extractionStatus: "not_applicable",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      legalSourceClass: "OFFICIAL_LEGISLATION",
      legalSourceClassConfirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Prompt 5 legal_analyses subcollection enforces project existence, owner CRUD, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Orphaned legal_analyses write without parent project MUST FAIL
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj")
      .collection("legal_analyses")
      .doc("la_orphan")
      .set({
        analysisId: "la_orphan",
        userId: ALICE_UID,
        projectId: "missing_proj",
        legalQuestion: "ما حكم الفصل 24؟",
        appliedSources: [],
        analysisNarrative: "نص",
        claims: [],
        uncertainties: [],
        missingEvidence: [],
        acceptedPassageIds: [],
        rejectedPassageIds: [],
        hasSufficientEvidence: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_law_2");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const laRef = projRef.collection("legal_analyses").doc("la_1");
  await assertSucceeds(
    laRef.set({
      analysisId: "la_1",
      userId: ALICE_UID,
      projectId: "proj_law_2",
      legalQuestion: "ما شروط صحة التوقيع الإلكتروني في القانون التونسي؟",
      sourceClassFilter: "OFFICIAL_LEGISLATION",
      temporalStatusFilter: "IN_FORCE",
      appliedSources: [
        {
          passageId: "psg_law_1",
          sourceId: "src_law_1",
          documentTitle: "مجلة الالتزامات والعقود",
          pageNumber: 5,
          sourceClass: "OFFICIAL_LEGISLATION",
          temporalStatus: "IN_FORCE",
          relevance: "نص تشريعي مباشر",
        },
      ],
      analysisNarrative: "يُعتد بالكتب الإلكتروني متى استوفى شروط التوثيق القانونية.",
      claims: [
        {
          claimText: "التوقيع الإلكتروني الموثق يساوي الكتب الخطي في الحجية.",
          statementKind: "LEGAL_TEXT",
          passageIds: ["psg_law_1"],
          supportingPassageIds: ["psg_law_1"],
          conflictingPassageIds: [],
          confidence: "HIGH",
          verificationStatus: "VERIFIED",
        },
      ],
      uncertainties: [],
      missingEvidence: [],
      acceptedPassageIds: ["psg_law_1"],
      rejectedPassageIds: [],
      hasSufficientEvidence: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(laRef.get());
  await assertSucceeds(projRef.collection("legal_analyses").get());

  // Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's legal_analyses
  const bobAliceProj = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_law_2");

  await assertFails(bobAliceProj.collection("legal_analyses").doc("la_1").get());
  await assertFails(bobAliceProj.collection("legal_analyses").get());
  await assertFails(
    bobAliceProj.collection("legal_analyses").doc("la_bob").set({
      analysisId: "la_bob",
      userId: ALICE_UID,
      projectId: "proj_law_2",
      legalQuestion: "حقن غير مصرح",
      appliedSources: [],
      analysisNarrative: "غير مصرح",
      claims: [],
      uncertainties: [],
      missingEvidence: [],
      acceptedPassageIds: [],
      rejectedPassageIds: [],
      hasSufficientEvidence: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobAliceProj.collection("legal_analyses").doc("la_1").update({
      acceptedPassageIds: [],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobAliceProj.collection("legal_analyses").doc("la_1").delete());
});

test("Prompt 5 Temporal status immutability blocks silent/unconfirmed overwrites while permitting explicit manual verification", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_law_temp");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Start with extracted/unconfirmed temporal status
  const srcRef = projRef.collection("sources").doc("src_temp_1");
  await assertSucceeds(
    srcRef.set({
      userId: ALICE_UID,
      projectId: "proj_law_temp",
      sourceId: "src_temp_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "الرائد الرسمي",
      title: "قانون عدد 57 لسنة 2000",
      pageCount: 3,
      sourceType: "LEGISLATION",
      language: "العربية",
      verificationStatus: "partially_verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      legalSourceClass: "OFFICIAL_LEGISLATION",
      legalSourceClassConfirmed: true,
      temporalStatus: "UNKNOWN",
      temporalStatusSource: "extracted",
      temporalStatusConfirmed: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 1. Silent update changing temporalStatus without temporalStatusSource='manual' & confirmed=true MUST FAIL
  await assertFails(
    srcRef.update({
      temporalStatus: "IN_FORCE",
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // 2. Automated overwrite ('auto', unconfirmed) MUST FAIL
  await assertFails(
    srcRef.update({
      temporalStatus: "IN_FORCE",
      temporalStatusSource: "auto",
      temporalStatusConfirmed: false,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // 3. Explicit manual verification with temporalStatusSource='manual' & temporalStatusConfirmed=true SUCCEEDS
  await assertSucceeds(
    srcRef.update({
      temporalStatus: "IN_FORCE",
      temporalStatusSource: "manual",
      temporalStatusConfirmed: true,
      promulgationDate: "2000-06-13",
      entryIntoForceDate: "2000-06-20",
      updatedAt: new Date(Date.now() - 700),
    })
  );

  // 4. Subsequent non-manual / unconfirmed overwrite on already-confirmed record MUST FAIL
  await assertFails(
    srcRef.update({
      temporalStatus: "REPEALED",
      temporalStatusSource: "auto",
      temporalStatusConfirmed: false,
      updatedAt: new Date(Date.now() - 600),
    })
  );

  // 5. Downgrading temporalStatusConfirmed to false MUST FAIL
  await assertFails(
    srcRef.update({
      temporalStatusConfirmed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 6. Legitimate manual amendment update with explicit manual + confirmed SUCCEEDS
  await assertSucceeds(
    srcRef.update({
      temporalStatus: "AMENDED",
      temporalStatusSource: "manual",
      temporalStatusConfirmed: true,
      lastAmendedDate: "2024-03-01",
      updatedAt: new Date(Date.now() - 400),
    })
  );
});

test("Prompt 6 SourceRecord Islamic madhhab, workGenre, and heritage edition fields persist, filter, and reject non-Islamic sourceTypes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_islamic_1");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Create FIQH_USUL source with MALIKI madhhab and complete heritage edition metadata
  const malikiRef = projRef.collection("sources").doc("src_maliki_1");
  await assertSucceeds(
    malikiRef.set({
      userId: ALICE_UID,
      projectId: "proj_islamic_1",
      sourceId: "src_maliki_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "ابن رشد الحفيد",
      title: "بداية المجتهد ونهاية المقتصد",
      pageCount: 250,
      sourceType: "FIQH_USUL",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: ["الفقه المالكي"],
      tags: ["البيوع"],
      fieldOrigins: {},
      madhhab: "MALIKI",
      madhhabConfirmed: true,
      authorSchool: "MALIKI",
      workGenre: "KHILAF",
      editionName: "الطبعة المحققة الأولى",
      editionYear: "2015",
      editorName: "د. عبد الله التركي",
      publisherName: "دار الرسالة",
      volumeCount: "4",
      numberingSystem: "PAGE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Update heritage edition fields on existing Islamic SourceRecord succeeds (verifies < 1000 expressions)
  await assertSucceeds(
    malikiRef.update({
      editionName: "الطبعة الثانية المنقحة",
      numberingSystem: "SECTION",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Filter sources by madhhab
  const qSnap = await assertSucceeds(
    projRef.collection("sources").where("madhhab", "==", "MALIKI").get()
  );
  if (qSnap.size !== 1 || qSnap.docs[0].id !== "src_maliki_1") {
    throw new Error(`Expected 1 MALIKI doc, got ${qSnap.size}`);
  }

  // 4. Reject madhhab field on non-Islamic sourceType (LEGISLATION)
  await assertFails(
    projRef.collection("sources").doc("src_bad_islamic").set({
      userId: ALICE_UID,
      projectId: "proj_islamic_1",
      sourceId: "src_bad_islamic",
      discoveryMethod: "MANUAL_ENTRY",
      sourceRole: "PRIMARY_SOURCE",
      author: "المشرع",
      title: "مجلة مدنية",
      pageCount: 10,
      sourceType: "LEGISLATION",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "not_applicable",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      madhhab: "MALIKI",
      madhhabConfirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Prompt 6 islamic_analyses subcollection enforces project existence, owner CRUD, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Orphaned islamic_analyses write without parent project MUST FAIL
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj")
      .collection("islamic_analyses")
      .doc("ia_orphan")
      .set({
        analysisId: "ia_orphan",
        userId: ALICE_UID,
        projectId: "missing_proj",
        researchQuestion: "ما حكم بيع الغرر؟",
        madhhabFilters: [],
        hiddenLabels: [],
        appliedSources: [],
        madhhabPositions: [],
        disagreements: [],
        analysisNarrative: "نص",
        claims: [],
        uncertainties: [],
        missingEvidence: [],
        acceptedPassageIds: [],
        rejectedPassageIds: [],
        hasSufficientEvidence: false,
        createdAt: now,
        updatedAt: now,
      })
  );

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_islamic_2");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const iaRef = projRef.collection("islamic_analyses").doc("ia_1");
  await assertSucceeds(
    iaRef.set({
      analysisId: "ia_1",
      userId: ALICE_UID,
      projectId: "proj_islamic_2",
      researchQuestion: "ما حكم بيع المعدوم في الفقه المالكي والحنفي؟",
      madhhabFilters: ["MALIKI", "HANAFI"],
      workGenreFilter: "FIQH_MANUAL",
      hiddenLabels: ["TAHQIQ_NOTE"],
      appliedSources: [
        {
          passageId: "psg_maliki_1",
          sourceId: "src_maliki_1",
          documentTitle: "المدونة",
          pageNumber: 12,
          pageDisplayLabel: "ص 12",
          pageVerificationRequired: false,
          madhhab: "MALIKI",
          workGenre: "FIQH_MANUAL",
          sourceLabel: "MATN",
          editionSummary: "دار الكتب العلمية",
          relevance: "أصل المسألة في المذهب",
        },
      ],
      madhhabPositions: [
        {
          madhhab: "MALIKI",
          scholarOrSource: "الإمام مالك — المدونة",
          positionText: "لا يجوز بيع الغرر الفاحش.",
          isScholarPersonalPosition: false,
          supportingPassageIds: ["psg_maliki_1"],
        },
      ],
      disagreements: [],
      analysisNarrative: "تحرير المسألة بناء على النصوص المالكية والحنفية.",
      claims: [
        {
          claimText: "نهى المالكية عن بيع الغرر الفاحش.",
          claimType: "MADHHAB",
          madhhabAttribution: "MALIKI",
          passageIds: ["psg_maliki_1"],
          supportingPassageIds: ["psg_maliki_1"],
          conflictingPassageIds: [],
          confidence: "HIGH",
          attributionNote: "",
        },
      ],
      uncertainties: [],
      missingEvidence: [],
      acceptedPassageIds: ["psg_maliki_1"],
      rejectedPassageIds: [],
      hasSufficientEvidence: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(iaRef.get());
  await assertSucceeds(projRef.collection("islamic_analyses").get());

  // Cross-user isolation: Bob cannot read, list, create, update, or delete Alice's islamic_analyses
  const bobAliceProj = bobDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_islamic_2");

  await assertFails(bobAliceProj.collection("islamic_analyses").doc("ia_1").get());
  await assertFails(bobAliceProj.collection("islamic_analyses").get());
  await assertFails(
    bobAliceProj.collection("islamic_analyses").doc("ia_bob").set({
      analysisId: "ia_bob",
      userId: ALICE_UID,
      projectId: "proj_islamic_2",
      researchQuestion: "حقن غير مصرح",
      madhhabFilters: [],
      hiddenLabels: [],
      appliedSources: [],
      madhhabPositions: [],
      disagreements: [],
      analysisNarrative: "غير مصرح",
      claims: [],
      uncertainties: [],
      missingEvidence: [],
      acceptedPassageIds: [],
      rejectedPassageIds: [],
      hasSufficientEvidence: false,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    bobAliceProj.collection("islamic_analyses").doc("ia_1").update({
      acceptedPassageIds: [],
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(bobAliceProj.collection("islamic_analyses").doc("ia_1").delete());
});

test("Prompt 6 Cross-engine isolation blocks legalSourceClass on Islamic sources and Islamic fields on legal sources", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_isolation");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Valid Islamic source (FIQH_USUL)
  const islamicRef = projRef.collection("sources").doc("src_iso_islamic");
  await assertSucceeds(
    islamicRef.set({
      userId: ALICE_UID,
      projectId: "proj_isolation",
      sourceId: "src_iso_islamic",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "النووي",
      title: "المجموع شرح المهذب",
      pageCount: 100,
      sourceType: "FIQH_USUL",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      madhhab: "SHAFI_I",
      madhhabConfirmed: true,
      workGenre: "FIQH_MANUAL",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Updating Islamic source with legalSourceClass MUST FAIL
  await assertFails(
    islamicRef.update({
      legalSourceClass: "OFFICIAL_LEGISLATION",
      legalSourceClassConfirmed: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. Valid Legal source (LEGISLATION)
  const legalRef = projRef.collection("sources").doc("src_iso_legal");
  await assertSucceeds(
    legalRef.set({
      userId: ALICE_UID,
      projectId: "proj_isolation",
      sourceId: "src_iso_legal",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "الجمهورية التونسية",
      title: "مجلة الأحوال الشخصية",
      pageCount: 80,
      sourceType: "LEGISLATION",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      legalSourceClass: "OFFICIAL_LEGISLATION",
      legalSourceClassConfirmed: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Updating Legal source with madhhab or workGenre or numberingSystem MUST FAIL
  await assertFails(
    legalRef.update({
      madhhab: "MALIKI",
      madhhabConfirmed: true,
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertFails(
    legalRef.update({
      workGenre: "FIQH_MANUAL",
      updatedAt: new Date(Date.now() - 350),
    })
  );
  await assertFails(
    legalRef.update({
      numberingSystem: "HADITH_NUMBER",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});

test("Prompt 7 Part A PreviousStudies enforces METADATA_ONLY integrity, owner CRUD, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_prev_1");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Rejects fullTextAvailable=false with methodology or mainFindings or non-METADATA_ONLY status
  const badMetaRef = projRef.collection("previous_studies").doc("ps_bad_meta");
  await assertFails(
    badMetaRef.set({
      studyId: "ps_bad_meta",
      userId: ALICE_UID,
      projectId: "proj_prev_1",
      sourceId: "src_1",
      author: "باحث",
      title: "دراسة بدون نص كامل",
      institution: "جامعة تونس",
      year: "2022",
      researchTopic: "العقد الإلكتروني",
      researchQuestion: "ما أثر الرقمنة؟",
      methodology: "منهج مقارن مزعوم",
      sourcesUsed: [],
      fullTextAvailable: false,
      analysisStatus: "METADATA_ONLY",
      findingsAlignment: "UNASSESSED",
      identifiedGaps: [],
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    badMetaRef.set({
      studyId: "ps_bad_meta",
      userId: ALICE_UID,
      projectId: "proj_prev_1",
      sourceId: "src_1",
      author: "باحث",
      title: "دراسة بحالة غير مطابقة",
      institution: "جامعة تونس",
      year: "2022",
      researchTopic: "العقد الإلكتروني",
      researchQuestion: "ما أثر الرقمنة؟",
      sourcesUsed: [],
      fullTextAvailable: false,
      analysisStatus: "FULLTEXT_ANALYZED",
      findingsAlignment: "UNASSESSED",
      identifiedGaps: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Valid metadata-only study create succeeds
  const metaRef = projRef.collection("previous_studies").doc("ps_meta_ok");
  await assertSucceeds(
    metaRef.set({
      studyId: "ps_meta_ok",
      userId: ALICE_UID,
      projectId: "proj_prev_1",
      sourceId: "src_1",
      author: "د. كريم المنصوري",
      title: "حماية المستهلك في المعاملات الرقمية",
      institution: "جامعة منوبة",
      year: "2022",
      researchTopic: "المعاملات الرقمية",
      researchQuestion: "كيف يحمي القانون التونسي المستهلك الرقمي؟",
      sourcesUsed: ["مجلة الالتزامات والعقود"],
      fullTextAvailable: false,
      analysisStatus: "METADATA_ONLY",
      findingsAlignment: "UNASSESSED",
      identifiedGaps: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Valid full-text analyzed study create & update succeeds
  const fullRef = projRef.collection("previous_studies").doc("ps_full_1");
  await assertSucceeds(
    fullRef.set({
      studyId: "ps_full_1",
      userId: ALICE_UID,
      projectId: "proj_prev_1",
      sourceId: "src_2",
      author: "د. سلمى بن علي",
      title: "التوقيع الإلكتروني في الفقه والقانون",
      institution: "جامعة الزيتونة",
      year: "2023",
      researchTopic: "التوقيع الإلكتروني",
      researchQuestion: "ما مدى حجية التوقيع الإلكتروني؟",
      methodology: "منهج تحليلي مقارن",
      mainFindings: [
        { findingText: "توافق القواعد العامة مع التوقيع الموثوق", passageId: "psg_2", pageNumber: 15 },
      ],
      sourcesUsed: ["القانون التونسي عدد 83 لسنة 2000"],
      fullTextAvailable: true,
      analysisStatus: "FULLTEXT_ANALYZED",
      findingsAlignment: "AGREEMENT",
      identifiedGaps: ["قلة التطبيقات القضائية في العقود الذكية"],
      researcherNotes: "مرجع أساسي للفصل الثاني",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    fullRef.update({
      findingsAlignment: "PARTIAL",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Updating fullTextAvailable to false while leaving methodology fails
  await assertFails(
    fullRef.update({
      fullTextAvailable: false,
      analysisStatus: "METADATA_ONLY",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 4. Rejects orphaned previous_study on nonexistent project
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("nonexistent_proj")
      .collection("previous_studies")
      .doc("ps_orphan")
      .set({
        studyId: "ps_orphan",
        userId: ALICE_UID,
        projectId: "nonexistent_proj",
        sourceId: "src_1",
        author: "باحث",
        title: "دراسة يتيمة",
        institution: "",
        year: "2020",
        researchTopic: "",
        researchQuestion: "",
        sourcesUsed: [],
        fullTextAvailable: false,
        analysisStatus: "METADATA_ONLY",
        findingsAlignment: "UNASSESSED",
        identifiedGaps: [],
        createdAt: now,
        updatedAt: now,
      })
  );

  // 5. Unauthenticated & cross-user isolation
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_prev_1").collection("previous_studies").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_prev_1").collection("previous_studies").doc("ps_full_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_prev_1").collection("previous_studies").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_prev_1").collection("previous_studies").doc("ps_full_1").delete()
  );

  // Owner read & delete succeed
  await assertSucceeds(projRef.collection("previous_studies").get());
  await assertSucceeds(metaRef.delete());
});

test("Prompt 7 Part B ComparativeAnalyses enforces linked independent analyses, immutable IDs, and owner-only access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_comp_1");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Rejects comparative analysis without both legalAnalysisId and islamicAnalysisId
  const missingRef = projRef.collection("comparative_analyses").doc("cmp_missing_id");
  await assertFails(
    missingRef.set({
      comparisonId: "cmp_missing_id",
      userId: ALICE_UID,
      projectId: "proj_comp_1",
      comparativeQuestion: "ضمانات التعاقد الإلكتروني",
      legalSubQuestion: "أحكام التوقيع الإلكتروني في القانون التونسي",
      islamicSubQuestion: "حكم التعاقد بوسائل الاتصال في الفقه الإسلامي",
      legalAnalysisId: "leg_1",
      islamicAnalysisId: "",
      legalSourceSummary: "ملخص قانوني",
      islamicSourceSummary: "ملخص شرعي",
      terminologyMappings: [],
      pointsOfAgreement: [],
      pointsOfDifference: [],
      comparativeSynthesis: "تركيب مقارن",
      methodologicalWarnings: ["ضابط عدم الإسقاط الاصطلاحي"],
      hasSufficientEvidence: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Valid create succeeds
  const compRef = projRef.collection("comparative_analyses").doc("cmp_ok_1");
  await assertSucceeds(
    compRef.set({
      comparisonId: "cmp_ok_1",
      userId: ALICE_UID,
      projectId: "proj_comp_1",
      comparativeQuestion: "حجية التعاقد الإلكتروني بين القانون التونسي والفقه المالكي",
      legalSubQuestion: "شروط التوقيع الإلكتروني الموثوق في القانون التونسي",
      islamicSubQuestion: "انعقاد البيع بالمراسلة في المذهب المالكي",
      legalAnalysisId: "leg_session_1",
      islamicAnalysisId: "isl_session_1",
      legalSourceSummary: "القانون عدد 83 لسنة 2000",
      islamicSourceSummary: "المختصر الفقهي",
      terminologyMappings: [
        {
          legalTerm: "التوقيع الإلكتروني الموثوق",
          islamicTerm: "الشهادة والكتابة المستبينة المرسومة",
          scopeDifference: "توثيق رقمي تشريعي مقابل ضابط الاستيثاق الفقهي",
          projectionWarning: "لا يُسقط المصطلح القانوني على الفقه دون تمييز",
        },
      ],
      pointsOfAgreement: [
        {
          title: "توثيق الإرادة ومنع الغرر",
          legalPositionSummary: "اشتراط الثقة والسلامة في الإمضاء",
          islamicPositionSummary: "اعتبار الكتابة الموثقة مع انتفاء الجهالة",
          legalPassageIds: ["p_leg_1"],
          islamicPassageIds: ["p_isl_1"],
        },
      ],
      pointsOfDifference: [],
      comparativeSynthesis: "تلاقي وظيفي في التوثيق مع اختلاف الأساس التشريعي والفقهي.",
      methodologicalWarnings: ["ضابط عدم الإسقاط الاصطلاحي"],
      hasSufficientEvidence: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Updating researcherConclusion succeeds; tampering with linked analysis IDs fails
  await assertSucceeds(
    compRef.update({
      researcherConclusion: "الخلاصة المقارنة المعتمدة من الباحث.",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    compRef.update({
      legalAnalysisId: "tampered_leg_id",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 4. Rejects orphan on nonexistent project & denies Bob / unauthenticated
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("nonexistent_proj")
      .collection("comparative_analyses")
      .doc("cmp_orphan")
      .set({
        comparisonId: "cmp_orphan",
        userId: ALICE_UID,
        projectId: "nonexistent_proj",
        comparativeQuestion: "سؤال",
        legalSubQuestion: "",
        islamicSubQuestion: "",
        legalAnalysisId: "leg_1",
        islamicAnalysisId: "isl_1",
        legalSourceSummary: "",
        islamicSourceSummary: "",
        terminologyMappings: [],
        pointsOfAgreement: [],
        pointsOfDifference: [],
        comparativeSynthesis: "",
        methodologicalWarnings: [],
        hasSufficientEvidence: false,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_comp_1").collection("comparative_analyses").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_comp_1").collection("comparative_analyses").doc("cmp_ok_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_comp_1").collection("comparative_analyses").doc("cmp_ok_1").delete()
  );

  // 5. Owner read & delete succeed
  await assertSucceeds(projRef.collection("comparative_analyses").get());
  await assertSucceeds(compRef.delete());
});

test("Prompt 8a Test 10 & 12: review_suggestions enforces Part A issueType enum, PENDING create, EDITED text guard, and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_rev_8a");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Rejects Part B issueType (e.g., METHODOLOGY or TERMINOLOGY)
  const badPartBRef = projRef.collection("review_suggestions").doc("sug_partb");
  await assertFails(
    badPartBRef.set({
      suggestionId: "sug_partb",
      userId: ALICE_UID,
      projectId: "proj_rev_8a",
      sessionId: "sess_8a_1",
      scope: "PARAGRAPH",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 10 },
      passageId: "sec_sec_1_p0_0_10",
      originalText: "النص الأصلي",
      proposedText: "النص المعدل",
      issueType: "METHODOLOGY",
      explanation: "تعليل خارج النطاق.",
      severity: "MAJOR",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 2. Rejects creating suggestion directly with status != PENDING
  const badStatusRef = projRef.collection("review_suggestions").doc("sug_bad_status");
  await assertFails(
    badStatusRef.set({
      suggestionId: "sug_bad_status",
      userId: ALICE_UID,
      projectId: "proj_rev_8a",
      sessionId: "sess_8a_1",
      scope: "PARAGRAPH",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 10 },
      passageId: "sec_sec_1_p0_0_10",
      originalText: "على الباحثون",
      proposedText: "على الباحثين",
      issueType: "GRAMMAR",
      explanation: "مجرور بالياء.",
      severity: "MAJOR",
      status: "ACCEPTED",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Valid PENDING suggestion create succeeds
  const sugRef = projRef.collection("review_suggestions").doc("sug_ok_1");
  await assertSucceeds(
    sugRef.set({
      suggestionId: "sug_ok_1",
      userId: ALICE_UID,
      projectId: "proj_rev_8a",
      sessionId: "sess_8a_1",
      scope: "SENTENCE",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 6, endOffset: 18 },
      passageId: "sec_sec_1_p0_6_18",
      originalText: "على الباحثون",
      proposedText: "على الباحثين",
      issueType: "GRAMMAR",
      explanation: "الاسم المجرور بحرف الجر يُجر بالياء لأنه جمع مذكر سالم.",
      severity: "MAJOR",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Rejects EDITED transition without researcherEditedText or without reviewedAt
  await assertFails(
    sugRef.update({
      status: "EDITED",
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    sugRef.update({
      status: "ACCEPTED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 5. Valid EDITED transition with researcherEditedText & reviewedAt succeeds
  await assertSucceeds(
    sugRef.update({
      status: "EDITED",
      researcherEditedText: "على الباحثين المختصين",
      reviewedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 6. Rejects tampering with immutable originalText / issueType
  await assertFails(
    sugRef.update({
      originalText: "نص مغاير",
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // 7. Cross-user (Bob) and unauthenticated access denied
  const bobAliceProj = bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_rev_8a");
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_rev_8a").collection("review_suggestions").get());
  await assertFails(bobAliceProj.collection("review_suggestions").doc("sug_ok_1").get());
  await assertFails(bobAliceProj.collection("review_suggestions").get());
  await assertFails(
    bobAliceProj.collection("review_suggestions").doc("sug_bob").set({
      suggestionId: "sug_bob",
      userId: ALICE_UID,
      projectId: "proj_rev_8a",
      sessionId: "sess_8a_1",
      scope: "SENTENCE",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 5 },
      passageId: "sec_sec_1_p0_0_5",
      originalText: "أصل",
      proposedText: "مقترح",
      issueType: "CLARITY",
      explanation: "غير مصرح.",
      severity: "MINOR",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobAliceProj.collection("review_suggestions").doc("sug_ok_1").delete());

  // 8. Owner list & delete succeed
  await assertSucceeds(projRef.collection("review_suggestions").get());
  await assertSucceeds(sugRef.delete());
});

test("Prompt 8a Test 11 & 12: review_sessions enforces immutability once completed and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_sess_8a");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Open session create succeeds
  const openSessRef = projRef.collection("review_sessions").doc("sess_open_1");
  await assertSucceeds(
    openSessRef.set({
      sessionId: "sess_open_1",
      userId: ALICE_UID,
      projectId: "proj_sess_8a",
      scope: "SECTION",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 120 },
      language: "AR",
      suggestionsGenerated: 4,
      suggestionsAccepted: 0,
      suggestionsRejected: 0,
      startedAt: now,
      aiInvoked: false,
    })
  );

  // 2. Completing open session with valid counts & completedAt succeeds
  await assertSucceeds(
    openSessRef.update({
      suggestionsAccepted: 2,
      suggestionsRejected: 1,
      completedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Updating ALREADY COMPLETED session MUST FAIL (immutable once completed)
  await assertFails(
    openSessRef.update({
      suggestionsAccepted: 3,
      suggestionsRejected: 1,
    })
  );

  // 4. Session created directly with completedAt set MUST ALSO FAIL any update
  const completedSessRef = projRef.collection("review_sessions").doc("sess_done_1");
  await assertSucceeds(
    completedSessRef.set({
      sessionId: "sess_done_1",
      userId: ALICE_UID,
      projectId: "proj_sess_8a",
      scope: "FULL_RESEARCH",
      targetRef: { sectionId: "", paragraphIndex: 0, startOffset: 0, endOffset: 0 },
      language: "AR",
      suggestionsGenerated: 2,
      suggestionsAccepted: 1,
      suggestionsRejected: 1,
      startedAt: now,
      completedAt: now,
      aiInvoked: true,
    })
  );
  await assertFails(
    completedSessRef.update({
      suggestionsAccepted: 2,
    })
  );

  // 5. Rejects non-AR language or accepted+rejected > generated
  await assertFails(
    projRef.collection("review_sessions").doc("sess_bad_lang").set({
      sessionId: "sess_bad_lang",
      userId: ALICE_UID,
      projectId: "proj_sess_8a",
      scope: "PARAGRAPH",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 20 },
      language: "EN",
      suggestionsGenerated: 1,
      suggestionsAccepted: 0,
      suggestionsRejected: 0,
      startedAt: now,
      aiInvoked: false,
    })
  );
  await assertFails(
    projRef.collection("review_sessions").doc("sess_bad_sum").set({
      sessionId: "sess_bad_sum",
      userId: ALICE_UID,
      projectId: "proj_sess_8a",
      scope: "PARAGRAPH",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 20 },
      language: "AR",
      suggestionsGenerated: 1,
      suggestionsAccepted: 1,
      suggestionsRejected: 1,
      startedAt: now,
      aiInvoked: false,
    })
  );

  // 6. Cross-user & unauthenticated isolation on review_sessions
  const bobAliceProj = bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_sess_8a");
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_sess_8a").collection("review_sessions").get());
  await assertFails(bobAliceProj.collection("review_sessions").doc("sess_open_1").get());
  await assertFails(bobAliceProj.collection("review_sessions").get());
  await assertFails(bobAliceProj.collection("review_sessions").doc("sess_open_1").delete());

  // Owner read & delete succeed
  await assertSucceeds(projRef.collection("review_sessions").get());
  await assertSucceeds(openSessRef.delete());
});

test("Prompt 8b Test 13: review_suggestions supports Part B dimensions, rejects dimension/issueType mismatch, and isolates across users", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_rev_8b");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // 1. Valid creates across all 5 Part B dimensions with optional traceable links succeed
  const partBCases = [
    {
      id: "sug_meth_1",
      dimension: "METHODOLOGY",
      issueType: "METHOD_MISSING",
      extra: {},
    },
    {
      id: "sug_sci_1",
      dimension: "SCIENCE",
      issueType: "POSSIBLE_MISATTRIBUTION",
      extra: { linkedFootnoteId: "fn_1", linkedPassageId: "psg_1" },
    },
    {
      id: "sug_term_1",
      dimension: "TERMINOLOGY",
      issueType: "DISCIPLINE_MISMATCH",
      extra: {},
    },
    {
      id: "sug_struct_1",
      dimension: "STRUCTURE",
      issueType: "HEADING_CONTENT_MISMATCH",
      extra: { targetOutlineNodeId: "node_1" },
    },
    {
      id: "sug_guide_1",
      dimension: "GUIDE_COMPLIANCE",
      issueType: "GUIDE_RULE_UNVERIFIED",
      extra: { linkedGuideRuleId: "rule_1" },
    },
  ];

  for (const c of partBCases) {
    await assertSucceeds(
      projRef.collection("review_suggestions").doc(c.id).set({
        suggestionId: c.id,
        userId: ALICE_UID,
        projectId: "proj_rev_8b",
        sessionId: "sess_8b_1",
        dimension: c.dimension,
        scope: "SECTION",
        targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 30 },
        passageId: `sec_sec_1_p0_0_30_${c.id}`,
        originalText: "النص المرصود في المبحث",
        proposedText: "التوصية الأكاديمية",
        issueType: c.issueType,
        explanation: "تعليل أكاديمي محدد.",
        severity: "MODERATE",
        status: "PENDING",
        ...c.extra,
        createdAt: now,
        updatedAt: now,
      })
    );
  }

  // 2. Rejects mismatched dimension and issueType (e.g. dimension=METHODOLOGY with GUIDE_PAGE_LIMIT_EXCEEDED)
  await assertFails(
    projRef.collection("review_suggestions").doc("sug_mismatch").set({
      suggestionId: "sug_mismatch",
      userId: ALICE_UID,
      projectId: "proj_rev_8b",
      sessionId: "sess_8b_1",
      dimension: "METHODOLOGY",
      scope: "SECTION",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 20 },
      passageId: "sec_sec_1_p0_0_20",
      originalText: "نص",
      proposedText: "مقترح",
      issueType: "GUIDE_PAGE_LIMIT_EXCEEDED",
      explanation: "تصنيف متعارض مع البعد.",
      severity: "MAJOR",
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // 3. Rejects mutating immutable dimension on update
  await assertFails(
    projRef.collection("review_suggestions").doc("sug_meth_1").update({
      dimension: "SCIENCE",
      reviewedAt: new Date(Date.now() - 400),
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // 4. Cross-user isolation and unauthenticated denial
  const bobAliceProj = bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_rev_8b");
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_rev_8b").collection("review_suggestions").get()
  );
  await assertFails(bobAliceProj.collection("review_suggestions").doc("sug_meth_1").get());
  await assertFails(bobAliceProj.collection("review_suggestions").get());
  await assertFails(bobAliceProj.collection("review_suggestions").doc("sug_meth_1").delete());

  // 5. Owner get & list succeed
  await assertSucceeds(projRef.collection("review_suggestions").doc("sug_sci_1").get());
  await assertSucceeds(projRef.collection("review_suggestions").get());
});

test("Prompt 8b Test 14: review_sessions supports Part B dimensions and preserves immutability once completed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_sess_8b");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const sessRef = projRef.collection("review_sessions").doc("sess_guide_8b");
  await assertSucceeds(
    sessRef.set({
      sessionId: "sess_guide_8b",
      userId: ALICE_UID,
      projectId: "proj_sess_8b",
      dimension: "GUIDE_COMPLIANCE",
      scope: "FULL_RESEARCH",
      targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 0 },
      language: "AR",
      suggestionsGenerated: 3,
      suggestionsAccepted: 0,
      suggestionsRejected: 0,
      startedAt: now,
      aiInvoked: false,
    })
  );

  // Reject changing immutable dimension
  await assertFails(
    sessRef.update({
      dimension: "STRUCTURE",
      suggestionsAccepted: 1,
    })
  );

  // Complete session
  await assertSucceeds(
    sessRef.update({
      suggestionsAccepted: 2,
      suggestionsRejected: 1,
      completedAt: new Date(Date.now() - 300),
    })
  );

  // Completed session cannot be modified
  await assertFails(
    sessRef.update({
      suggestionsAccepted: 3,
    })
  );

  // Bob isolation
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_sess_8b").collection("review_sessions").get()
  );
});

test("Prompt 8b Test 15: No suggestion can transition to ACCEPTED without a corresponding revision or decision log", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_accept_guard");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const sugRevRef = projRef.collection("review_suggestions").doc("sug_need_rev");
  const sugLogRef = projRef.collection("review_suggestions").doc("sug_need_log");

  for (const [ref, id] of [
    [sugRevRef, "sug_need_rev"],
    [sugLogRef, "sug_need_log"],
  ]) {
    await assertSucceeds(
      ref.set({
        suggestionId: id,
        userId: ALICE_UID,
        projectId: "proj_accept_guard",
        sessionId: "sess_guard_1",
        dimension: "METHODOLOGY",
        scope: "SECTION",
        targetRef: { sectionId: "sec_1", paragraphIndex: 0, startOffset: 0, endOffset: 15 },
        passageId: `psg_${id}`,
        originalText: "نص أصلي",
        proposedText: "توصية مقترحة",
        issueType: "METHOD_MISSING",
        explanation: "تعليل منهجي.",
        severity: "MAJOR",
        status: "PENDING",
        createdAt: now,
        updatedAt: now,
      })
    );
  }

  // 1. Direct ACCEPTED update WITHOUT appliedRevisionId or appliedDecisionLogId MUST FAIL
  await assertFails(
    sugRevRef.update({
      status: "ACCEPTED",
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 2. Direct ACCEPTED update pointing to a NON-EXISTENT revision MUST FAIL
  await assertFails(
    sugRevRef.update({
      status: "ACCEPTED",
      appliedRevisionId: "nonexistent_rev_id",
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 3. Direct ACCEPTED update pointing to a NON-EXISTENT ai_logs entry MUST FAIL
  await assertFails(
    sugLogRef.update({
      status: "ACCEPTED",
      appliedDecisionLogId: "nonexistent_log_id",
      reviewedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 4. Batched create of revisions/{revId} + ACCEPTED update with appliedRevisionId SUCCEEDS
  const revId = "rev_accept_1";
  const revRef = projRef.collection("revisions").doc(revId);
  const revBatch = aliceDb.batch();
  revBatch.set(revRef, {
    userId: ALICE_UID,
    projectId: "proj_accept_guard",
    sectionId: "sec_1",
    sectionTitle: "المبحث الأول",
    previousContent: "نص أصلي",
    newContent: "نص محدث",
    actionType: "AI_ACCEPTED",
    changeReason: "اعتماد مقترح المراجعة",
    createdAt: now,
  });
  revBatch.update(sugRevRef, {
    status: "ACCEPTED",
    appliedRevisionId: revId,
    reviewedAt: new Date(Date.now() - 400),
    updatedAt: new Date(Date.now() - 400),
  });
  await assertSucceeds(revBatch.commit());

  // 5. Batched create of ai_logs/{logId} + ACCEPTED update with appliedDecisionLogId SUCCEEDS
  const logId = "log_accept_1";
  const logRef = projRef.collection("ai_logs").doc(logId);
  const logBatch = aliceDb.batch();
  logBatch.set(logRef, {
    userId: ALICE_UID,
    projectId: "proj_accept_guard",
    sectionId: "sec_1",
    assistanceMode: "ANALYTICAL_ASSIST",
    taskLabel: "اعتماد توصية المنهجية",
    originalText: "نص أصلي",
    suggestedText: "توصية مقترحة",
    rationale: "تعليل منهجي.",
    decision: "ACCEPTED",
    createdAt: now,
    updatedAt: now,
  });
  logBatch.update(sugLogRef, {
    status: "ACCEPTED",
    appliedDecisionLogId: logId,
    reviewedAt: new Date(Date.now() - 300),
    updatedAt: new Date(Date.now() - 300),
  });
  await assertSucceeds(logBatch.commit());
});

test("Prompt 9 Test 13: integrity_checks and integrity_issues are scoped to project owner and enforce warningOnly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_integrity_13");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Owner can create integrity_check
  await assertSucceeds(
    projRef.collection("integrity_checks").doc("chk_1").set({
      checkId: "chk_1",
      userId: ALICE_UID,
      projectId: "proj_integrity_13",
      checkType: "CITATION_INSPECTION",
      similarityThreshold: 0.65,
      totalIssues: 1,
      totalCandidates: 0,
      summaryAr: "فحص التوثيق والحواشي",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can create integrity_issue with warningOnly=true
  await assertSucceeds(
    projRef.collection("integrity_issues").doc("iss_1").set({
      issueId: "iss_1",
      userId: ALICE_UID,
      projectId: "proj_integrity_13",
      checkId: "chk_1",
      issueType: "MISSING_PAGE_REFERENCE",
      severity: "MEDIUM",
      sectionId: "sec_1",
      sectionTitle: "المبحث الأول",
      descriptionAr: "الحاشية مرتبطة بمصدر لكنها تفتقر إلى رقم الصفحة.",
      status: "OPEN",
      warningOnly: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  // warningOnly=false MUST FAIL
  await assertFails(
    projRef.collection("integrity_issues").doc("iss_bad").set({
      issueId: "iss_bad",
      userId: ALICE_UID,
      projectId: "proj_integrity_13",
      checkId: "chk_1",
      issueType: "MISSING_PAGE_REFERENCE",
      severity: "HIGH",
      descriptionAr: "وصف",
      status: "OPEN",
      warningOnly: false,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can update issue status only
  await assertSucceeds(
    projRef.collection("integrity_issues").doc("iss_1").update({
      status: "REVIEWED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or write Alice's integrity_checks or integrity_issues
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_integrity_13").collection("integrity_checks").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_integrity_13").collection("integrity_issues").get()
  );
});

test("Prompt 9 Test 14: similarity_candidates rejects writes referencing non-existent sourcePassage and rejects PLAGIARISM label", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_sim_14");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Seed source + real passage
  const srcRef = projRef.collection("sources").doc("src_sim_1");
  await assertSucceeds(
    srcRef.set({
      userId: ALICE_UID,
      projectId: "proj_sim_14",
      sourceId: "src_sim_1",
      discoveryMethod: "UPLOADED_FILE",
      sourceRole: "PRIMARY_SOURCE",
      author: "د. محمد علي",
      title: "الالتزامات في القانون التونسي",
      pageCount: 10,
      sourceType: "LEGAL_BOOK",
      language: "العربية",
      verificationStatus: "verified",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    srcRef.collection("passages").doc("psg_real_1").set({
      passageId: "psg_real_1",
      userId: ALICE_UID,
      projectId: "proj_sim_14",
      sourceId: "src_sim_1",
      documentTitle: "الالتزامات في القانون التونسي",
      pageNumber: 12,
      startOffset: 0,
      endOffset: 90,
      text: "يقوم العقد في القانون المدني على تطابق الإرادتين وتوفر الرضا الصحيح.",
      keywords: ["العقد", "القانون", "المدني", "تطابق", "الارادتين", "الرضا"],
      documentType: "LEGAL_BOOK",
      sourceRole: "PRIMARY_SOURCE",
      author: "د. محمد علي",
      language: "العربية",
      researchDomain: "LEGAL",
      verificationStatus: "verified",
      versionNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid candidate referencing psg_real_1 SUCCEEDS
  await assertSucceeds(
    projRef.collection("similarity_candidates").doc("cand_valid").set({
      candidateId: "cand_valid",
      userId: ALICE_UID,
      projectId: "proj_sim_14",
      checkId: "chk_sim_1",
      manuscriptParagraphRef: {
        sectionId: "sec_1",
        sectionTitle: "المبحث الأول",
        paragraphIndex: 0,
        charStart: 0,
        charEnd: 75,
      },
      manuscriptExcerpt: "يقوم العقد في القانون المدني على تطابق الإرادتين.",
      sourcePassageId: "psg_real_1",
      sourceId: "src_sim_1",
      sourceTitle: "الالتزامات في القانون التونسي",
      sourcePageNumber: 12,
      sourceExcerpt: "يقوم العقد في القانون المدني على تطابق الإرادتين وتوفر الرضا الصحيح.",
      similarityScore: 0.78,
      overlapLength: 48,
      classification: "SUSPICIOUS_PARAPHRASE",
      matchedTokens: ["العقد", "القانون", "المدني"],
      createdAt: now,
    })
  );

  // Non-existent passageId MUST FAIL
  await assertFails(
    projRef.collection("similarity_candidates").doc("cand_missing_psg").set({
      candidateId: "cand_missing_psg",
      userId: ALICE_UID,
      projectId: "proj_sim_14",
      checkId: "chk_sim_1",
      manuscriptParagraphRef: {
        sectionId: "sec_1",
        sectionTitle: "المبحث الأول",
        paragraphIndex: 0,
        charStart: 0,
        charEnd: 40,
      },
      manuscriptExcerpt: "مقتطف",
      sourcePassageId: "nonexistent_passage_id",
      sourceId: "src_sim_1",
      sourceTitle: "الالتزامات في القانون التونسي",
      sourcePageNumber: 12,
      sourceExcerpt: "مقتطف مصدري",
      similarityScore: 0.80,
      overlapLength: 30,
      classification: "SUSPICIOUS_PARAPHRASE",
      matchedTokens: ["العقد"],
      createdAt: now,
    })
  );

  // Classification PLAGIARISM MUST FAIL
  await assertFails(
    projRef.collection("similarity_candidates").doc("cand_plag").set({
      candidateId: "cand_plag",
      userId: ALICE_UID,
      projectId: "proj_sim_14",
      checkId: "chk_sim_1",
      manuscriptParagraphRef: {
        sectionId: "sec_1",
        sectionTitle: "المبحث الأول",
        paragraphIndex: 0,
        charStart: 0,
        charEnd: 40,
      },
      manuscriptExcerpt: "مقتطف",
      sourcePassageId: "psg_real_1",
      sourceId: "src_sim_1",
      sourceTitle: "الالتزامات في القانون التونسي",
      sourcePageNumber: 12,
      sourceExcerpt: "مقتطف مصدري",
      similarityScore: 0.90,
      overlapLength: 30,
      classification: "PLAGIARISM",
      matchedTokens: ["العقد"],
      createdAt: now,
    })
  );
});

test("Prompt 9 Test 15: ownership_tests allow owner CRUD with required disclaimer and reject cross-user/unauth/grade fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_own_15");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const validOwnership = {
    testId: "own_1",
    userId: ALICE_UID,
    projectId: "proj_own_15",
    sectionId: "sec_1",
    sectionTitle: "المبحث الأول: التراضي",
    questionsAndAnswers: [
      {
        questionIndex: 0,
        questionAr: "لماذا اخترت هذا المنهج/المقاربة هنا؟",
        answer: "لأن طبيعة المقارنة بين الفصل 2 والفقه المالكي تتطلب المنهج المقارن.",
      },
    ],
    disclaimerAr: "أداة تعليمية للاستعداد للمناقشة — ليست اختباراً لأصالة التأليف",
    createdAt: now,
    updatedAt: now,
  };

  // Owner create succeeds
  await assertSucceeds(projRef.collection("ownership_tests").doc("own_1").set(validOwnership));

  // Unauthenticated and cross-user reads/writes FAIL
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_own_15").collection("ownership_tests").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_own_15").collection("ownership_tests").doc("own_1").get()
  );

  // Reject any grade or authorship score field
  await assertFails(
    projRef.collection("ownership_tests").doc("own_graded").set({
      ...validOwnership,
      testId: "own_graded",
      grade: 95,
    })
  );

  // Owner update succeeds
  await assertSucceeds(
    projRef.collection("ownership_tests").doc("own_1").update({
      sectionTitle: "المبحث الأول: التراضي الإلكتروني",
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Owner delete succeeds
  await assertSucceeds(projRef.collection("ownership_tests").doc("own_1").delete());
});

test("Prompt 9 Test 16 & 17: ai_logs records all Prompt 9 audit fields, is immutable after decision, and cannot be deleted", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_ailog_16");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const logRef = projRef.collection("ai_logs").doc("log_p9_1");
  await assertSucceeds(
    logRef.set({
      interventionId: "log_p9_1",
      userId: ALICE_UID,
      projectId: "proj_ailog_16",
      sectionId: "sec_1",
      targetSectionId: "sec_1",
      assistanceMode: "ANALYTICAL_ASSIST",
      interventionType: "LEGAL_ANALYSIS",
      taskLabel: "تحليل قانوني تونسي",
      researcherInstruction: "تحليل الفصل 242 م.ا.ع",
      originalText: "العقد شريعة المتعاقدين",
      suggestedText: "ينص الفصل 242 من مجلة الالتزامات والعقود على القوة الملزمة للعقد.",
      aiSuggestion: "ينص الفصل 242 من مجلة الالتزامات والعقود على القوة الملزمة للعقد.",
      decision: "PENDING",
      modelName: "gemini-3.8-flash",
      logged: true,
      timestamp: now,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Transition from PENDING to EDITED_ACCEPTED succeeds
  await assertSucceeds(
    logRef.update({
      decision: "EDITED_ACCEPTED",
      researcherEdit: "ينص الفصل 242 م.ا.ع على القوة الملزمة للاتفاق.",
      acceptedText: "ينص الفصل 242 م.ا.ع على القوة الملزمة للاتفاق.",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Immutable once decision != PENDING: further updates MUST FAIL
  await assertFails(
    logRef.update({
      decision: "REJECTED",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Append-only: delete MUST FAIL even for owner or Bob
  await assertFails(logRef.delete());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_ailog_16").collection("ai_logs").doc("log_p9_1").delete()
  );
});

test("Prompt 10 Test 14: exports subcollection enforces ownership, parent project existence, and schema bounds for DOCX and PDF", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Orphan export without parent project MUST FAIL
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("projects")
      .doc("missing_proj_exp")
      .collection("exports")
      .doc("exp_orphan")
      .set({
        exportId: "exp_orphan",
        userId: ALICE_UID,
        projectId: "missing_proj_exp",
        format: "DOCX",
        fileName: "thesis_v1.docx",
        filePath: "/data/user/0/files/thesis_v1.docx",
        documentVersion: 1,
        exportedAt: now,
        status: "SUCCESS",
        validationChecks: ["أجزاء OOXML مكتملة"],
      })
  );

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_exp_14");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  // Owner DOCX export record succeeds
  await assertSucceeds(
    projRef.collection("exports").doc("exp_docx_1").set({
      exportId: "exp_docx_1",
      userId: ALICE_UID,
      projectId: "proj_exp_14",
      format: "DOCX",
      fileName: "thesis_v1.docx",
      filePath: "/data/user/0/files/thesis_v1.docx",
      documentVersion: 1,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["أجزاء OOXML مكتملة (9)", "تطابق الهوامش 2/2"],
    })
  );

  // Owner PDF export record (with FAILED status + errorMessage) succeeds
  await assertSucceeds(
    projRef.collection("exports").doc("exp_pdf_2").set({
      exportId: "exp_pdf_2",
      userId: ALICE_UID,
      projectId: "proj_exp_14",
      format: "PDF",
      fileName: "thesis_v2.pdf",
      filePath: "/data/user/0/files/thesis_v2.pdf",
      documentVersion: 2,
      exportedAt: now,
      status: "FAILED",
      validationChecks: ["فحص ترويسة %PDF-: فشل"],
      errorMessage: "الملف لا يبدأ بترويسة %PDF-",
    })
  );

  // Owner get & list succeed
  await assertSucceeds(projRef.collection("exports").doc("exp_docx_1").get());
  await assertSucceeds(projRef.collection("exports").get());

  // Invalid format / @DocumentId id / future timestamp rejected
  await assertFails(
    projRef.collection("exports").doc("exp_bad_fmt").set({
      exportId: "exp_bad_fmt",
      userId: ALICE_UID,
      projectId: "proj_exp_14",
      format: "RTF",
      fileName: "thesis.rtf",
      filePath: "/tmp/thesis.rtf",
      documentVersion: 3,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["ok"],
    })
  );
  await assertFails(
    projRef.collection("exports").doc("exp_bad_id").set({
      id: "exp_bad_id",
      exportId: "exp_bad_id",
      userId: ALICE_UID,
      projectId: "proj_exp_14",
      format: "DOCX",
      fileName: "thesis.docx",
      filePath: "/tmp/thesis.docx",
      documentVersion: 3,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["ok"],
    })
  );
  await assertFails(
    projRef.collection("exports").doc("exp_future").set({
      exportId: "exp_future",
      userId: ALICE_UID,
      projectId: "proj_exp_14",
      format: "DOCX",
      fileName: "thesis.docx",
      filePath: "/tmp/thesis.docx",
      documentVersion: 3,
      exportedAt: new Date(Date.now() + 60000),
      status: "SUCCESS",
      validationChecks: ["ok"],
    })
  );
});

test("Prompt 10 Test 15: exports subcollection enforces cross-user and unauthenticated isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_exp_15");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  await assertSucceeds(
    projRef.collection("exports").doc("exp_15").set({
      exportId: "exp_15",
      userId: ALICE_UID,
      projectId: "proj_exp_15",
      format: "DOCX",
      fileName: "thesis_v1.docx",
      filePath: "/data/user/0/files/thesis_v1.docx",
      documentVersion: 1,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["valid"],
    })
  );

  // Unauthenticated read/list/write MUST FAIL
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_15").collection("exports").doc("exp_15").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_15").collection("exports").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_15").collection("exports").doc("exp_unauth").set({
      exportId: "exp_unauth",
      userId: ALICE_UID,
      projectId: "proj_exp_15",
      format: "PDF",
      fileName: "hack.pdf",
      filePath: "/tmp/hack.pdf",
      documentVersion: 2,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["ok"],
    })
  );

  // Cross-user Bob read/list/create MUST FAIL
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_15").collection("exports").doc("exp_15").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_15").collection("exports").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_15").collection("exports").doc("exp_bob").set({
      exportId: "exp_bob",
      userId: BOB_UID,
      projectId: "proj_exp_15",
      format: "PDF",
      fileName: "bob.pdf",
      filePath: "/tmp/bob.pdf",
      documentVersion: 2,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["ok"],
    })
  );
});

test("Prompt 10 Test 16: exports history is immutable after creation (no update or delete even by owner)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_exp_16");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const expRef = projRef.collection("exports").doc("exp_immutable");
  await assertSucceeds(
    expRef.set({
      exportId: "exp_immutable",
      userId: ALICE_UID,
      projectId: "proj_exp_16",
      format: "PDF",
      fileName: "thesis_v1.pdf",
      filePath: "/data/user/0/files/thesis_v1.pdf",
      documentVersion: 1,
      exportedAt: now,
      status: "SUCCESS",
      validationChecks: ["%PDF- valid"],
    })
  );

  // Owner update MUST FAIL
  await assertFails(
    expRef.update({
      status: "FAILED",
      errorMessage: "tampered",
    })
  );

  // Owner delete MUST FAIL
  await assertFails(expRef.delete());

  // Cross-user update/delete MUST FAIL
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("projects").doc("proj_exp_16").collection("exports").doc("exp_immutable").delete()
  );
});

test("Prompt 12 Test 17: EXTERNAL_URL sources persist with strict engineAffiliation and reject invalid/mutated engineAffiliation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 2000);

  const projRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("projects")
    .doc("proj_ext_12");
  await assertSucceeds(projRef.set(validProjectPayload(ALICE_UID)));

  const islamicRef = projRef.collection("sources").doc("src_ext_islamic");
  await assertSucceeds(
    islamicRef.set({
      userId: ALICE_UID,
      projectId: "proj_ext_12",
      sourceId: "src_ext_islamic",
      discoveryMethod: "EXTERNAL_URL",
      sourceRole: "PRIMARY_SOURCE",
      author: "ابن رشد الحفيد",
      title: "بداية المجتهد — باب الغرر",
      pageCount: 1,
      sourceType: "FIQH_USUL",
      language: "العربية",
      verificationStatus: "partially_verified",
      sourceUrl: "https://shamela.ws/book/21696/512",
      extractionMethod: "GEMINI_URL_CONTEXT",
      engineAffiliation: "ENGINE_ISLAMIC",
      manualExcerpt: "واتفقوا على أن الغرر الكثير في المبيعات لا يجوز.",
      manualExcerptPage: 1,
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: ["البحث الشرعي الخارجي"],
      tags: ["shamela.ws", "ENGINE_ISLAMIC"],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  const legalRef = projRef.collection("sources").doc("src_ext_legal");
  await assertSucceeds(
    legalRef.set({
      userId: ALICE_UID,
      projectId: "proj_ext_12",
      sourceId: "src_ext_legal",
      discoveryMethod: "EXTERNAL_URL",
      sourceRole: "PRIMARY_SOURCE",
      author: "Légifrance (legifrance.gouv.fr)",
      title: "Code civil — Article 1101",
      pageCount: 1,
      sourceType: "LEGISLATION",
      language: "العربية والفرنسية",
      verificationStatus: "partially_verified",
      sourceUrl: "https://www.legifrance.gouv.fr/codes/article_lc/LEGIARTI000032006577",
      extractionMethod: "GEMINI_URL_CONTEXT",
      engineAffiliation: "ENGINE_LEGAL",
      manualExcerpt: "Le contrat est un accord de volontés entre deux ou plusieurs personnes.",
      manualExcerptPage: 1,
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: ["البحث القانوني الخارجي"],
      tags: ["legifrance.gouv.fr", "ENGINE_LEGAL"],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Engine-isolated query for ENGINE_ISLAMIC returns ONLY Islamic external source
  const islamicSnap = await assertSucceeds(
    projRef.collection("sources").where("engineAffiliation", "==", "ENGINE_ISLAMIC").get()
  );
  if (islamicSnap.size !== 1 || islamicSnap.docs[0].id !== "src_ext_islamic") {
    throw new Error("Expected strictly 1 ENGINE_ISLAMIC external source");
  }

  // Engine-isolated query for ENGINE_LEGAL returns ONLY Legal external source
  const legalSnap = await assertSucceeds(
    projRef.collection("sources").where("engineAffiliation", "==", "ENGINE_LEGAL").get()
  );
  if (legalSnap.size !== 1 || legalSnap.docs[0].id !== "src_ext_legal") {
    throw new Error("Expected strictly 1 ENGINE_LEGAL external source");
  }

  // Reject EXTERNAL_URL with ENGINE_NEUTRAL or invalid engineAffiliation
  await assertFails(
    projRef.collection("sources").doc("src_ext_bad_engine").set({
      userId: ALICE_UID,
      projectId: "proj_ext_12",
      sourceId: "src_ext_bad_engine",
      discoveryMethod: "EXTERNAL_URL",
      sourceRole: "PRIMARY_SOURCE",
      author: "Test",
      title: "Invalid neutral external source",
      pageCount: 1,
      sourceType: "OTHER",
      language: "العربية",
      verificationStatus: "unverified",
      sourceUrl: "https://shamela.ws/book/1/1",
      extractionMethod: "GEMINI_URL_CONTEXT",
      engineAffiliation: "ENGINE_NEUTRAL",
      extractionStatus: "extracted",
      hasOcrPages: false,
      collections: [],
      tags: [],
      fieldOrigins: {},
      createdAt: now,
      updatedAt: now,
    })
  );

  // Reject mutating engineAffiliation from ENGINE_ISLAMIC to ENGINE_LEGAL
  await assertFails(
    islamicRef.update({
      engineAffiliation: "ENGINE_LEGAL",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
