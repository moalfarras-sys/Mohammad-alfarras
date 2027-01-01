import { Client } from "pg";

// Per-request clients. Hyperdrive owns the upstream pool and verifies the origin CA.
export async function cmsQuery<T>(connection: string, sql: string, values: unknown[] = []): Promise<T> {
  const client = new Client({ connectionString: connection, connectionTimeoutMillis: 8000, query_timeout: 10000 });
  try {
    await client.connect();
    await client.query("begin read only");
    await client.query("set local role anon");
    const result = await client.query(sql, values);
    await client.query("commit");
    if (result.rows.length !== 1) throw new Error("Missing public CMS snapshot");
    return result.rows[0].snapshot as T;
  } finally {
    await client.end();
  }
}

type Row = Record<string, unknown>;
export type PublishedProduct = {
  product: Row | null;
  screenshots: Row[];
  faqs: Row[];
  releases: (Row & { assets: Row[] })[];
  settings: { value: Row; updated_at: string } | null;
  legacy: { value_json: Row } | null;
};

export function publishedProduct(connection: string, slug: string) {
  if (slug !== "moplayer" && slug !== "moplayer2") throw new Error("Unknown product");
  return cmsQuery<PublishedProduct>(connection, `
    select jsonb_build_object(
      'product', (select to_jsonb(p) from public.app_products p where slug=$1),
      'screenshots', array(select to_jsonb(s) from public.app_screenshots s where product_slug=$1 order by sort_order),
      'faqs', array(select to_jsonb(f) from public.app_faqs f where product_slug=$1 order by sort_order),
      'releases', array(select to_jsonb(r) || jsonb_build_object('assets',
          array(select to_jsonb(a) from public.app_release_assets a where a.release_id=r.id order by a.created_at))
        from public.app_releases r where product_slug=$1 and is_published order by published_at desc),
      'settings', (select jsonb_build_object('value',value,'updated_at',updated_at) from public.app_settings where key=$2),
      'legacy', (select jsonb_build_object('value_json',value_json) from public.site_settings where key=$2)
    ) as snapshot`, [slug, slug + "_public_config"]);
}

// Call only after application authorization. Restrict each transaction to the
// same role as the existing authenticated server-side Supabase client.
export async function withCmsAdmin<T>(connection: string, fn: (db: Client) => Promise<T>) {
  const db = new Client({ connectionString: connection, connectionTimeoutMillis: 8000, query_timeout: 10000 });
  try {
    await db.connect();
    await db.query("begin");
    await db.query("set local role service_role");
    const result = await fn(db);
    await db.query("commit");
    return result;
  } catch (error) {
    await db.query("rollback").catch(() => undefined);
    throw error;
  } finally {
    await db.end();
  }
}
