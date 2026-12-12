const i18n={
en:{
navProducts:"Products",navSecurity:"Privacy",navFounder:"Founder",navFaq:"FAQ",heroTitle:"Real tools.",heroAccent:"Zero distractions.",heroCopy:"Focused software that respects your files, your device and your privacy.",explore:"Explore products",githubOrg:"GitHub organization",productEyebrow:"The collection",productTitle:"Built for real work.",productIntro:"Three focused tools. One privacy-first standard.",valueLocalTitle:"Local-first",valueLocal:"Process files on your device where possible.",valueAdsTitle:"No ad distraction",valueAds:"Tools stay focused, with no ad-driven experience.",valueSubTitle:"No forced subscription",valueSub:"No mandatory paid plan to use the core product.",valueLightTitle:"Lightweight",valueLight:"Designed to minimize browser and device overhead.",releaseEyebrow:"Release feed",releaseTitle:"Latest releases",galleryEyebrow:"Product preview",galleryTitle:"Interface-led by purpose.",securityEyebrow:"Privacy & security",securityTitle:"Your files stay yours.",securityCopy:"DISHA LABS designs local-first experiences. We do not claim offline or private processing beyond what each product explicitly implements.",securityLearn:"Read product privacy details →",faqEyebrow:"FAQ",faqTitle:"Clear answers.",faq1q:"Are APK downloads verified?",faq1a:"Only APK links backed by a published GitHub Release asset are shown. Signed-release verification and SHA-256 details appear before distribution.",faq2q:"Does Disha Pro Studio need an account?",faq2a:"The product is browser-based. Account requirements can only be stated after the live site and its current behavior are verified.",faq3q:"Do the products collect data?",faq3a:"Privacy behavior varies by product and optional services. Read each repository privacy policy and network permissions before use.",founderEyebrow:"Founder & developer",founderCopy:"Building focused, lightweight tools under the DISHA LABS brand.",footerSlogan:"أدوات تخدمك، مش تستغلك.",support:"Support",brand:"Brand",loading:"Loading verified releases…"},
ar:{
navProducts:"المنتجات",navSecurity:"الخصوصية",navFounder:"المؤسس",navFaq:"الأسئلة",heroTitle:"أدوات حقيقية.",heroAccent:"بدون تشتيت.",heroCopy:"برامج مركزة تحترم ملفاتك وجهازك وخصوصيتك.",explore:"استكشف المنتجات",githubOrg:"منظمة GitHub",productEyebrow:"المجموعة",productTitle:"مصممة للشغل الحقيقي.",productIntro:"ثلاث أدوات مركزة. معيار واحد يضع الخصوصية أولًا.",valueLocalTitle:"معالجة محلية",valueLocal:"عالج ملفاتك على جهازك قدر الإمكان.",valueAdsTitle:"بدون إعلانات",valueAds:"تجربة مركزة بلا إعلانات مزعجة.",valueSubTitle:"بلا اشتراك إلزامي",valueSub:"لا اشتراك مدفوع إلزامي للوصول للوظائف الأساسية.",valueLightTitle:"خفيفة",valueLight:"مصممة لتقليل استهلاك المتصفح والجهاز.",releaseEyebrow:"الإصدارات",releaseTitle:"أحدث الإصدارات",galleryEyebrow:"معاينة المنتجات",galleryTitle:"واجهات مبنية للغرض.",securityEyebrow:"الخصوصية والأمان",securityTitle:"ملفاتك تبقى لك.",securityCopy:"تصمم DISHA LABS تجارب تعمل محليًا قدر الإمكان. لا ندعي الخصوصية أو العمل دون اتصال خارج ما يطبقه كل منتج فعلًا.",securityLearn:"اقرأ تفاصيل الخصوصية →",faqEyebrow:"الأسئلة الشائعة",faqTitle:"إجابات واضحة.",faq1q:"هل روابط APK موثقة؟",faq1a:"لا يظهر سوى APK مرتبط بملف منشور فعليًا في GitHub Release. تظهر بيانات التوقيع وSHA-256 قبل التوزيع النهائي.",faq2q:"هل Disha Pro Studio يحتاج حساب؟",faq2a:"المنتج يعمل في المتصفح. لا تؤكد متطلبات الحساب إلا بعد التحقق من رابط التشغيل الحالي.",faq3q:"هل تجمع المنتجات بيانات؟",faq3a:"تختلف الخصوصية حسب المنتج والخدمات الاختيارية. راجع سياسة الخصوصية وأذونات الشبكة في مستودع كل منتج.",founderEyebrow:"المؤسس والمطور",founderCopy:"بناء أدوات خفيفة ومركزة تحت علامة DISHA LABS.",footerSlogan:"أدوات تخدمك، مش تستغلك.",support:"الدعم",brand:"العلامة",loading:"جارٍ تحميل الإصدارات المتحقق منها…"}
};

let language=localStorage.getItem("disha-language")||"en";
function applyLanguage(lang){
language=lang;document.documentElement.lang=lang;document.documentElement.dir=lang==="ar"?"rtl":"ltr";
document.querySelectorAll("[data-i18n]").forEach(el=>{const key=el.dataset.i18n;if(i18n[lang][key])el.textContent=i18n[lang][key]});
document.getElementById("language-toggle").textContent=lang==="ar"?"English":"العربية";
localStorage.setItem("disha-language",lang);renderProducts(window.__products||[]);
}
document.getElementById("language-toggle").addEventListener("click",()=>applyLanguage(language==="ar"?"en":"ar"));

const savedTheme=localStorage.getItem("disha-theme");
if(savedTheme==="light")document.documentElement.classList.add("light");
document.getElementById("theme-toggle").addEventListener("click",()=>{document.documentElement.classList.toggle("light");localStorage.setItem("disha-theme",document.documentElement.classList.contains("light")?"light":"dark")});
document.querySelector(".nav-toggle").addEventListener("click",e=>{const open=document.getElementById("nav-links").classList.toggle("open");e.currentTarget.setAttribute("aria-expanded",String(open))});

function escapeHtml(value){return String(value).replace(/[&<>"']/g,c=>({"&":"&amp;","<":"&lt;",">":"&gt;",'"':"&quot;","'":"&#39;"}[c]))}
function renderProducts(products){
const grid=document.getElementById("product-grid");grid.innerHTML="";
products.forEach((p,index)=>{
const name=language==="ar"&&p.name_ar?p.name_ar:p.name;
const desc=language==="ar"&&p.description_ar?p.description_ar:p.description;
const features=language==="ar"&&p.features_ar?p.features_ar:p.features;
const unavailable=p.availability==="pending"||p.availability==="unavailable";
const download=p.downloadUrl&&p.downloadUrl.startsWith("https://")&&p.downloadUrl.includes("/releases/download/");
grid.insertAdjacentHTML("beforeend",`<article class="product-card"><div class="card-top"><span class="card-index">0${index+1} / DISHA</span><div class="card-icon ${p.accent||""}">${escapeHtml(p.mark)}</div></div><div class="card-body"><span class="availability">${escapeHtml(p.availabilityLabel||p.availability)}</span><h3>${escapeHtml(name)}</h3><p>${escapeHtml(desc)}</p><ul class="feature-list">${features.map(f=>`<li>${escapeHtml(f)}</li>`).join("")}</ul><div class="card-actions">${download?`<a class="button primary" href="${escapeHtml(p.downloadUrl)}" rel="noopener">Download APK</a>`:`<a class="button primary" href="${escapeHtml(p.repository)}" target="_blank" rel="noopener">${p.launchUrl?"View repository":"Download pending"}</a>`}${p.launchUrl?`<a class="button ghost" href="${escapeHtml(p.launchUrl)}" target="_blank" rel="noopener">Launch Web App</a>`:p.featuresUrl?`<a class="button ghost" href="${escapeHtml(p.featuresUrl)}" target="_blank" rel="noopener">View Features</a>`:""}<a class="button ghost" href="${escapeHtml(p.repository)}" target="_blank" rel="noopener">GitHub Source</a>${p.privacyUrl?`<a class="button ghost" href="${escapeHtml(p.privacyUrl)}" target="_blank" rel="noopener">Privacy Policy</a>`:""}${p.changelogUrl?`<a class="button ghost" href="${escapeHtml(p.changelogUrl)}" target="_blank" rel="noopener">Changelog</a>`:""}</div></div></article>`);
});
}

async function loadProducts(){
try{const res=await fetch("products.json",{cache:"no-store"});if(!res.ok)throw new Error("products.json unavailable");const data=await res.json();window.__products=data.products||[];renderProducts(window.__products)}catch(e){window.__products=[];document.getElementById("product-grid").innerHTML='<p>Product data is temporarily unavailable.</p>'}
}

async function loadReleases(){
const feed=document.getElementById("release-feed");
try{
const res=await fetch("products.json",{cache:"no-store"});if(!res.ok)throw new Error("release data unavailable");const data=await res.json();
const entries=data.products.flatMap(p=>(p.releases||[]).map(r=>({product:p.name,...r})));
if(!entries.length){feed.innerHTML="<p>No published signed APK releases are currently verified.</p>";return}
feed.innerHTML=entries.map(r=>`<div class="release-item"><div><b>${escapeHtml(r.product)} ${escapeHtml(r.tag||"")}</b><br><small>${escapeHtml(r.status||"")}${r.sha256?" · SHA-256 verified":""}</small></div>${r.url?`<a href="${escapeHtml(r.url)}" target="_blank" rel="noopener">View release</a>`:""}</div>`).join("");
}catch(e){feed.innerHTML="<p>Verified release information could not be loaded.</p>"}
}

loadProducts();loadReleases();applyLanguage(language);
