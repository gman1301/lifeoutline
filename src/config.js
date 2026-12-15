// LifeOutline connection settings. The publishable key is safe to ship in an app:
// every row is protected by row-level security, so each person can only reach their own data.
window.LO_CONFIG = {
  url: "__SUPABASE_URL__",
  key: "__SUPABASE_PUBLISHABLE_KEY__"
};
