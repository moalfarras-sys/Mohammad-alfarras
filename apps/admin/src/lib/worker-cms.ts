import { withCmsAdmin } from "@moalfarras/db";
import { requireAdminRole } from "@/lib/admin-auth";
import type { WebsiteCmsData } from "./website-cms";

export async function readDashboard(connection: string) {
  await requireAdminRole();
  return withCmsAdmin(connection, async db => {
    const { rows } = await db.query<{ snapshot: WebsiteCmsData }>(`select jsonb_build_object(
      'settings', array(select jsonb_build_object('key',key,'value_json',value_json) from public.site_settings order by key),
      'pages', array(select to_jsonb(p) from public.pages p order by slug),
      'pageTranslations', array(select to_jsonb(p) from public.page_translations p),
      'mediaAssets', array(select to_jsonb(m) from public.media_assets m order by type,id limit 80),
      'projects', array(select to_jsonb(w) from public.work_projects w order by sort_order),
      'projectTranslations', array(select to_jsonb(w) from public.work_project_translations w),
      'projectMetrics', array(select to_jsonb(w) from public.work_project_metrics w order by sort_order),
      'services', array(select to_jsonb(s) from public.service_offerings s order by sort_order),
      'serviceTranslations', array(select to_jsonb(s) from public.service_offering_translations s),
      'messages', array(select to_jsonb(m) from public.contact_messages m order by created_at desc limit 80)
    ) as snapshot`);
    return rows[0].snapshot;
  });
}

export async function writeConfig(connection: string, slug: string, payload: unknown) {
  await requireAdminRole("admin");
  if (slug !== "moplayer" && slug !== "moplayer2") throw new Error("Unknown product");
  await withCmsAdmin(connection, db => db.query(
    `insert into public.app_settings(key,value,description,updated_at) values ($1,$2::jsonb,$3,now())
     on conflict(key) do update set value=excluded.value,updated_at=now()`,
    [slug + "_public_config", JSON.stringify(payload), "Public runtime configuration for " + slug],
  ));
}

export async function updateSetting(connection: string, key: string, update: (value: unknown) => unknown) {
  await requireAdminRole();
  return withCmsAdmin(connection, async db => {
    const { rows } = await db.query("select value_json from public.site_settings where key=$1 for update", [key]);
    const value = update(rows[0]?.value_json ?? {});
    await db.query(`insert into public.site_settings(key,value_json) values ($1,$2::jsonb)
      on conflict(key) do update set value_json=excluded.value_json`, [key, JSON.stringify(value)]);
  });
}
