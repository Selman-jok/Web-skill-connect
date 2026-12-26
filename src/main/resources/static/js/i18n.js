export const AMHARIC = {
  "Skill Connect": "ስኪል ኮኔክት",
  "Find the right professional for your project": "ለሥራዎ ተስማሚ ባለሙያ ያግኙ",
  "Compare local professionals, see their past work and reviews, and request a service when you’re ready.": "በአቅራቢያዎ ያሉ ባለሙያዎችን ያወዳድሩ፣ የቀድሞ ሥራዎቻቸውንና አስተያየቶቻቸውን ይመልከቱ፣ ዝግጁ ሲሆኑም አገልግሎት ይጠይቁ።",
  "Trade, skill, or professional": "ሙያ፣ ክህሎት ወይም ባለሙያ",
  "Search": "ፈልግ",
  "Verified professionals": "የተረጋገጡ ባለሙያዎች",
  "Browse nearby": "አቅራቢያዎን ያስሱ",
  "Browse by trade": "በሙያ ያስሱ",
  "Featured professionals": "የተመረጡ ባለሙያዎች",
  "Offer your services": "አገልግሎትዎን ያቅርቡ",
  "Join as a professional": "እንደ ባለሙያ ይመዝገቡ",
  "Find professionals": "ባለሙያዎችን ያግኙ",
  "API Tester": "የኤፒአይ መሞከሪያ",
  "Sign in": "ግባ",
  "Sign out": "ውጣ",
  "Join": "ተመዝገብ",
  "Dashboard": "ዋና ገጽ",
  "My requests": "ጥያቄዎቼ",
  "Requests": "ጥያቄዎች",
  "Favorites": "ተወዳጆች",
  "Messages": "መልዕክቶች",
  "Profile": "መገለጫ",
  "Portfolio": "የሥራ ናሙናዎች",
  "Analytics": "ትንታኔ",
  "Verification": "ማረጋገጫ",
  "Workers": "ባለሙያዎች",
  "Customers": "ደንበኞች",
  "Jobs": "ሥራዎች",
  "Verification requests": "የማረጋገጫ ጥያቄዎች",
  "Settings": "ቅንብሮች",
  "Notifications": "ማሳወቂያዎች",
  "Available": "ዝግጁ",
  "Busy": "ሥራ ላይ",
  "Use my location": "አካባቢዬን ተጠቀም",
  "Try Addis Ababa demo": "የአዲስ አበባ ሙከራ ይሞክሩ",
  "Request a service": "አገልግሎት ይጠይቁ",
  "View profile": "መገለጫ ይመልከቱ",
  "Electrician": "የኤሌክትሪክ ባለሙያ",
  "Plumber": "የውሃ ቧንቧ ባለሙያ",
  "Carpenter": "አናጺ",
  "Painter": "ቀለም ቀቢ",
  "Cleaner": "የጽዳት ባለሙያ",
  "Solar Technician": "የፀሐይ ኃይል ቴክኒሻን",
  "Mason": "ድንጋይና ግንበኛ",
  "Welder": "ብረት በያጅ",
  "Mechanic": "መካኒክ",
  "Gardener": "የአትክልት ቦታ ባለሙያ",
  "Handyman": "የጥገና ባለሙያ",
  "Tiler": "የሰድር ባለሙያ",
  "Roofer": "የጣሪያ ባለሙያ",
  "Locksmith": "የመቆለፊያ ባለሙያ",
  "HVAC Technician": "የአየር ማቀዝቀዣ ቴክኒሻን",
  "CCTV Installer": "የደህንነት ካሜራ ገጣሚ",
  "Network Technician": "የኔትወርክ ቴክኒሻን",
  "Appliance Repair": "የቤት መሣሪያ ጥገና",
  "Furniture Assembly": "የቤት ዕቃ መገጣጠም",
  "Pest Control": "የተባይ ቁጥጥር",
  "Glass Installer": "የመስታወት ገጣሚ",
  "pending": "በጥበቃ ላይ",
  "accepted": "ተቀባይነት አግኝቷል",
  "in_progress": "በሂደት ላይ",
  "completed": "ተጠናቋል",
  "confirmed": "ተረጋግጧል",
  "cancelled": "ተሰርዟል",
  "rejected": "ውድቅ ተደርጓል",
  "approved": "ተፈቅዷል",
  "in_review": "በግምገማ ላይ",
  "not_submitted": "አልቀረበም"
};

export function getLang() {
  return localStorage.getItem("skillconnect_lang") || "en";
}

export function setLang(lang) {
  localStorage.setItem("skillconnect_lang", lang);
  document.documentElement.lang = lang;
}

export function t(key) {
  if (getLang() === "am" && Object.hasOwn(AMHARIC, key)) {
    return AMHARIC[key];
  }
  return key;
}
