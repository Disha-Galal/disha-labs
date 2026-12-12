const i18n={
en:{menu:'Menu',skip:'Skip to content',zero:'ZERO ADS',first:'PRIVACY FIRST',light:'LIGHTWEIGHT',issue1:'FileKit issues',issue2:'Translator issues',issue3:'Studio documentation',preview:'interface preview',
navProducts:"Products",navSecurity:"Privacy",navFounder:"Founder",navFaq:"FAQ",heroTitle:"Real tools.",heroAccent:"Zero distractions.",heroCopy:"Focused software that respects your files, your device and your privacy.",explore:"Explore products",githubOrg:"GitHub organization",productEyebrow:"The collection",productTitle:"Built for real work.",productIntro:"Three focused tools. One privacy-first standard.",valueLocalTitle:"Local-first",valueLocal:"Process files on your device where possible.",valueAdsTitle:"No ad distraction",valueAds:"Tools stay focused, with no ad-driven experience.",valueSubTitle:"No forced subscription",valueSub:"No mandatory paid plan to use the core product.",valueLightTitle:"Lightweight",valueLight:"Designed to minimize browser and device overhead.",releaseEyebrow:"Release feed",releaseTitle:"Latest releases",galleryEyebrow:"Product preview",galleryTitle:"Interface-led by purpose.",securityEyebrow:"Privacy & security",securityTitle:"Your files stay yours.",securityCopy:"This site stores your language and theme locally. Screen Translator runs OCR on your device. Optional Gemini translation sends selected text to Google.",securityLearn:"Screen Translator privacy policy →",faqEyebrow:"FAQ",faqTitle:"Clear answers.",faq1q:"Are APK downloads verified?",faq1a:"Only APK links backed by a published GitHub Release asset are shown. Signed-release verification and SHA-256 details appear before distribution.",faq2q:"Does Disha Pro Studio need an account?",faq2a:"The product is browser-based. Account requirements can only be stated after the live site and its current behavior are verified.",faq3q:"Do the products collect data?",faq3a:"Privacy behavior varies by product and optional services. Read each repository privacy policy and network permissions before use.",founderEyebrow:"Founder & developer",founderCopy:"Building focused, lightweight tools under the DISHA LABS brand.",footerSlogan:"أدوات تخدمك، مش تستغلك.",support:"Support",brand:"Brand",loading:"Loading verified releases…"},
ar:{menu:'القائمة',skip:'تخطَّ إلى المحتوى',zero:'بدون إعلانات',first:'الخصوصية أولًا',light:'خفيف',issue1:'مشكلات FileKit',issue2:'مشكلات المترجم',issue3:'دليل Studio',preview:'معاينة الواجهة',
navProducts:"المنتجات",navSecurity:"الخصوصية",navFounder:"المؤسس",navFaq:"الأسئلة",heroTitle:"أدوات حقيقية.",heroAccent:"بدون تشتيت.",heroCopy:"برامج مركزة تحترم ملفاتك وجهازك وخصوصيتك.",explore:"استكشف المنتجات",githubOrg:"منظمة GitHub",productEyebrow:"المجموعة",productTitle:"مصممة للشغل الحقيقي.",productIntro:"ثلاث أدوات مركزة. معيار واحد يضع الخصوصية أولًا.",valueLocalTitle:"معالجة محلية",valueLocal:"عالج ملفاتك على جهازك قدر الإمكان.",valueAdsTitle:"بدون إعلانات",valueAds:"تجربة مركزة بلا إعلانات مزعجة.",valueSubTitle:"بلا اشتراك إلزامي",valueSub:"لا اشتراك مدفوع إلزامي للوصول للوظائف الأساسية.",valueLightTitle:"خفيفة",valueLight:"مصممة لتقليل استهلاك المتصفح والجهاز.",releaseEyebrow:"الإصدارات",releaseTitle:"أحدث الإصدارات",galleryEyebrow:"معاينة المنتجات",galleryTitle:"واجهات مبنية للغرض.",securityEyebrow:"الخصوصية والأمان",securityTitle:"ملفاتك تبقى لك.",securityCopy:"يحفظ الموقع اللغة والمظهر على جهازك. يتعرف مترجم الشاشة على النص محليًا. إذا اخترت ترجمة Gemini، يُرسل النص المحدد إلى Google.",securityLearn:"سياسة خصوصية مترجم الشاشة ←",faqEyebrow:"الأسئلة الشائعة",faqTitle:"إجابات واضحة.",faq1q:"هل روابط APK موثقة؟",faq1a:"لا يظهر سوى APK مرتبط بملف منشور فعليًا في GitHub Release. تظهر بيانات التوقيع وSHA-256 قبل التوزيع النهائي.",faq2q:"هل Disha Pro Studio يحتاج حساب؟",faq2a:"المنتج يعمل في المتصفح. لا تؤكد متطلبات الحساب إلا بعد التحقق من رابط التشغيل الحالي.",faq3q:"هل تجمع المنتجات بيانات؟",faq3a:"تختلف الخصوصية حسب المنتج والخدمات الاختيارية. راجع سياسة الخصوصية وأذونات الشبكة في مستودع كل منتج.",founderEyebrow:"المؤسس والمطور",founderCopy:"بناء أدوات خفيفة ومركزة تحت علامة DISHA LABS.",footerSlogan:"أدوات تخدمك، مش تستغلك.",support:"الدعم",brand:"العلامة",loading:"جارٍ تحميل الإصدارات المتحقق منها…"}
};

const byId = id => document.getElementById(id);
const detail = document.querySelector("[data-product]");
const repositories = {
  "disha-filekit": "dishafile",
  "disha-screen-translator": "disha.screen.translator-",
  "disha-pro-studio": "disha-pro-studio"
};
let products;
function preference(key, value) {
  try {
    if (value === undefined) return localStorage.getItem(key);
    localStorage.setItem(key, value);
  } catch { /* Preferences remain in memory when storage is disabled. */ }
}
let language = preference("disha-language") === "ar" ? "ar" : "en";
const t = (en, ar) => language === "ar" ? ar : en;

function element(tag, text, className) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text) node.textContent = text;
  return node;
}
function link(url, label, style) {
  const a = element("a", label, style);
  a.href = url;
  if (url.startsWith("https://")) {
    a.target = "_blank";
    a.rel = "noopener noreferrer";
  }
  return a;
}
function releaseMatches(repo, release) {
  return /^[\w-][\w.-]*$/.test(release.tag) && release.url === repo + "/releases/tag/" + release.tag;
}
function signedRelease(p) {
  return p.releases.find(r => {
    if (!releaseMatches(p.repository, r) || r.signed !== true || !/^[a-f\d]{64}$/i.test(r.sha256)) return false;
    const filename = p.downloadUrl?.split("/").pop();
    return Number.isSafeInteger(r.sizeBytes) && r.sizeBytes > 0 && /^[\w.-]+\.apk$/.test(filename) &&
      p.downloadUrl === p.repository + "/releases/download/" + r.tag + "/" + filename;
  });
}
function releaseSize(release) {
  const size = (release.sizeBytes / 1e6).toFixed(2) + " MB";
  return release.architecture ? size + " · " + release.architecture : size;
}
function checksum(p, release) {
  const row = element("p", "", "checksum");
  row.dir = "ltr";
  row.append(link(p.downloadUrl + ".sha256", "SHA-256"), " ", element("code", release.sha256));
  return row;
}
function renderProduct(p, index) {
  const isWeb = p.id === "disha-pro-studio";
  const launch = isWeb && p.launchUrl === "https://disha-pro-studio.disha-labs.workers.dev";
  const signed = !isWeb && signedRelease(p);
  const actions = element("div", "", detail ? "hero-actions" : "card-actions");
  const add = (url, label, style = "ghost") => actions.append(link(url, label, "button " + style));
  if (signed) {
    add(p.downloadUrl, t("Download APK", "تحميل APK"), "primary");
    if (detail) add(signed.url, t("View release", "عرض الإصدار"));
  }
  if (launch) add(p.launchUrl, t("Launch Web App", "فتح التطبيق"), "primary");
  if (!detail) add(p.id + ".html", t("Product details", "تفاصيل المنتج"));
  const repo = p.repository;
  if (p.featuresUrl === repo + "#readme") add(p.featuresUrl, t("View Features", "المميزات"));
  add(repo, t("GitHub Source", "المصدر على GitHub"));
  if (p.privacyUrl === repo + "/blob/main/PRIVACY.md") add(p.privacyUrl, t("Privacy Policy", "سياسة الخصوصية"));
  if (p.changelogUrl === repo + "/blob/main/CHANGELOG.md") add(p.changelogUrl, t("Changelog", "سجل التغييرات"));
  if (detail) add("./", "DISHA LABS");
  const status = launch ? t("Available on Cloudflare Workers", "متاح على Cloudflare Workers")
    : signed ? signed.tag + " · " + releaseSize(signed) : t("Signed APK pending", "بانتظار إصدار APK موقّع");
  const features = element("ul", "", "feature-list");
  for (const feature of t(p.features, p.features_ar)) features.append(element("li", feature));
  const name = t(p.name, p.name_ar);
  const desc = element("p", t(p.description, p.description_ar));
  const badge = element("span", status, "availability");
  if (signed) badge.dir = "ltr";
  if (detail) {
    const category = isWeb ? t("Browser document studio", "استوديو مستندات في المتصفح")
      : t("Android utility", "أداة أندرويد");
    detail.replaceChildren(element("span", category, "eyebrow"), element("h1", name), desc, features, badge, actions);
    if (signed) detail.append(checksum(p, signed));
    return;
  }
  const card = element("article", "", "product-card");
  const top = element("div", "", "card-top");
  top.append(element("span", "0" + (index + 1) + " / DISHA", "card-index"), element("div", p.mark, "card-icon " + p.accent));
  const body = element("div", "", "card-body");
  body.append(badge, element("h3", name), desc, features, actions);
  card.append(top, body);
  byId("product-grid").append(card);
}
function render() {
  document.documentElement.lang = language;
  document.documentElement.dir = t("ltr", "rtl");
  document.querySelectorAll("[data-i18n]").forEach(el => el.textContent = i18n[language][el.dataset.i18n]);
  byId("language-toggle").textContent = t("العربية", "English");
  byId("language-toggle").ariaLabel = t("Switch language", "تغيير اللغة");
  byId("theme-toggle").ariaLabel = t("Toggle theme", "تغيير المظهر");
  if (!products) return;
  if (detail) {
    const product = products.find(p => p.id === detail.dataset.product);
    if (product) renderProduct(product);
    return;
  }
  const feed = byId("release-feed");
  byId("product-grid").replaceChildren();
  feed.replaceChildren();
  products.forEach((p, index) => {
    renderProduct(p, index);
    for (const r of p.releases.filter(r => releaseMatches(p.repository, r))) {
      const item = element("div", "", "release-item");
      const info = element("div");
      info.append(element("b", t(p.name, p.name_ar) + " " + r.tag), element("br"), element("small", t(r.status, r.status_ar)));
      if (r === signedRelease(p)) {
        const size = element("bdi", releaseSize(r));
        size.dir = "ltr";
        info.querySelector("small").append(" · ", size);
        info.append(checksum(p, r));
      }
      item.append(info, link(r.url, t("View release", "عرض الإصدار")));
      feed.append(item);
    }
  });
  if (!feed.childElementCount) feed.textContent = t("No releases yet.", "لا توجد إصدارات حاليًا.");
  if (!products.length) byId("product-grid").textContent = feed.textContent = t("Catalog unavailable.", "الكتالوج غير متاح حاليًا.");
}

byId("language-toggle").onclick = () => {
  language = t("ar", "en");
  preference("disha-language", language);
  render();
};
document.documentElement.classList.toggle("light", preference("disha-theme") === "light");
byId("theme-toggle").onclick = () => preference("disha-theme", document.documentElement.classList.toggle("light") ? "light" : "dark");
const menu = document.querySelector(".nav-toggle");
if (menu) {
  menu.onclick = () => menu.setAttribute("aria-expanded", String(byId("nav-links").classList.toggle("open")));
  byId("nav-links").onclick = () => {
    menu.setAttribute("aria-expanded", "false");
    byId("nav-links").classList.remove("open");
  };
}
render();
fetch("products.json", {cache: "no-store"}).then(response => {
  if (!response.ok) throw new Error("Catalog unavailable");
  return response.json();
}).then(data => {
  products = data.products.filter(p => Object.hasOwn(repositories, p.id) && p.repository === "https://github.com/Disha-Galal/" + repositories[p.id]);
}).catch(() => { products = []; }).finally(render);
