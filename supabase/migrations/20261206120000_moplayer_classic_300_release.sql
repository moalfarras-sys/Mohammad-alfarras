-- MoPlayer Classic 3.0.0 (code 34). Apply only after the signed GitHub release
-- assets under moplayer-android-3.0.0 have been verified publicly. Older releases stay in the table for rollback.
insert into public.app_releases
(product_slug,slug,version_name,version_code,release_notes,compatibility_notes,published_at,is_published)
values ('moplayer','moplayer-3.0.0','3.0.0',34,'MoPlayer Classic 3.0 "Living Experience": a living Home sky that follows the real time and your city''s weather (sun by the day''s sunrise and sunset, moon by its real phase, clouds, rain on the glass with a wiper, snow, fog and lightning), a guided setup after sign-in for language, look, backdrop, clock, layout, player and parental lock with a live preview, one design across every screen that follows your accent and Cinema, Living, Glass or Pure mode, a cleaner player with an Ends at time and track names such as English · 5.1, a larger sign-in brand, settings that preview each section, recent searches, branded posters for titles without artwork, Latin digits in Arabic, remote focus and Favorites fixes, and calm visuals chosen automatically on low-power TVs.',
'Recommended universal TV APK for Android 7.0+ with arm64-v8a and armeabi-v7a native code included.',now(),
not exists(select 1 from public.app_releases where product_slug='moplayer' and is_published and version_code>34))
on conflict(slug) do update set release_notes=excluded.release_notes,compatibility_notes=excluded.compatibility_notes,
version_code=excluded.version_code,version_name=excluded.version_name,is_published=excluded.is_published,updated_at=now();

insert into public.app_release_assets
(release_id,asset_type,label,abi,external_url,mime_type,file_size_bytes,checksum_sha256,is_primary)
select id,'apk','Recommended TV APK','universal','https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-universal-release.apk','application/vnd.android.package-archive',60763812,'d3a453f5a3a09af6091599c6cfd690116dbe5232bb484260c071680b2ce8ce87',true
from public.app_releases r where r.slug='moplayer-3.0.0'
and not exists(select 1 from public.app_release_assets a where a.release_id=r.id and a.abi='universal');
update public.app_release_assets a set external_url='https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-universal-release.apk',storage_bucket=null,storage_path=null,
file_size_bytes=60763812,checksum_sha256='d3a453f5a3a09af6091599c6cfd690116dbe5232bb484260c071680b2ce8ce87',is_primary=true
from public.app_releases r where r.id=a.release_id and r.slug='moplayer-3.0.0' and a.abi='universal';

insert into public.app_release_assets
(release_id,asset_type,label,abi,external_url,mime_type,file_size_bytes,checksum_sha256,is_primary)
select id,'apk','arm64-v8a sideload APK','arm64-v8a','https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-arm64-v8a-release.apk','application/vnd.android.package-archive',40305863,'029f278226350bbe27f1211ebf5332c8a74a44d3d72c9c0b2e97f05b215359b1',false
from public.app_releases r where r.slug='moplayer-3.0.0'
and not exists(select 1 from public.app_release_assets a where a.release_id=r.id and a.abi='arm64-v8a');
update public.app_release_assets a set external_url='https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-arm64-v8a-release.apk',storage_bucket=null,storage_path=null,
file_size_bytes=40305863,checksum_sha256='029f278226350bbe27f1211ebf5332c8a74a44d3d72c9c0b2e97f05b215359b1',is_primary=false
from public.app_releases r where r.id=a.release_id and r.slug='moplayer-3.0.0' and a.abi='arm64-v8a';

insert into public.app_release_assets
(release_id,asset_type,label,abi,external_url,mime_type,file_size_bytes,checksum_sha256,is_primary)
select id,'apk','armeabi-v7a sideload APK','armeabi-v7a','https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-armeabi-v7a-release.apk','application/vnd.android.package-archive',36610393,'fc2f396c9c3d27052f35f8d0133b398b78b5c17db3980729329d89e6cfda2abe',false
from public.app_releases r where r.slug='moplayer-3.0.0'
and not exists(select 1 from public.app_release_assets a where a.release_id=r.id and a.abi='armeabi-v7a');
update public.app_release_assets a set external_url='https://github.com/moalfarras-sys/Mohammad-alfarras/releases/download/moplayer-android-3.0.0/app-sideload-armeabi-v7a-release.apk',storage_bucket=null,storage_path=null,
file_size_bytes=36610393,checksum_sha256='fc2f396c9c3d27052f35f8d0133b398b78b5c17db3980729329d89e6cfda2abe',is_primary=false
from public.app_releases r where r.id=a.release_id and r.slug='moplayer-3.0.0' and a.abi='armeabi-v7a';

update public.app_releases set is_published=false,updated_at=now()
where product_slug='moplayer' and version_code<34 and is_published
and exists(select 1 from public.app_releases where slug='moplayer-3.0.0' and is_published);

insert into public.app_settings(key,value,description,updated_at)
values('moplayer_public_config','{"latestVersionCode":34,"latestVersionName":"3.0.0","update":{"latestVersionCode":34,"latestVersionName":"3.0.0","downloadUrl":"/api/app/download/latest?product=moplayer","apkSizeBytes":60763812,"checksumSha256":"d3a453f5a3a09af6091599c6cfd690116dbe5232bb484260c071680b2ce8ce87","releaseNotes":"MoPlayer Classic 3.0: a living Home sky with real weather, guided setup, one design on every screen, a cleaner player and many TV fixes."}}'::jsonb,'Public app runtime configuration.',now())
on conflict(key) do update set
value=coalesce(app_settings.value,'{}'::jsonb)||'{"latestVersionCode":34,"latestVersionName":"3.0.0"}'::jsonb||jsonb_build_object('update',coalesce(app_settings.value->'update','{}'::jsonb)||'{"latestVersionCode":34,"latestVersionName":"3.0.0","downloadUrl":"/api/app/download/latest?product=moplayer","apkSizeBytes":60763812,"checksumSha256":"d3a453f5a3a09af6091599c6cfd690116dbe5232bb484260c071680b2ce8ce87","releaseNotes":"MoPlayer Classic 3.0: a living Home sky with real weather, guided setup, one design on every screen, a cleaner player and many TV fixes."}'::jsonb),updated_at=now()
where coalesce((app_settings.value->>'latestVersionCode')::integer,0)<=34;

update public.site_settings set
value_json=coalesce(value_json,'{}'::jsonb)||'{"latestVersionCode":34,"latestVersionName":"3.0.0"}'::jsonb||jsonb_build_object('update',coalesce(value_json->'update','{}'::jsonb)||'{"latestVersionCode":34,"latestVersionName":"3.0.0","downloadUrl":"/api/app/download/latest?product=moplayer","apkSizeBytes":60763812,"checksumSha256":"d3a453f5a3a09af6091599c6cfd690116dbe5232bb484260c071680b2ce8ce87","releaseNotes":"MoPlayer Classic 3.0: a living Home sky with real weather, guided setup, one design on every screen, a cleaner player and many TV fixes."}'::jsonb)
where key='moplayer_public_config' and coalesce((value_json->>'latestVersionCode')::integer,0)<=34;

update public.app_products set android_min_sdk=24, android_target_sdk=36 where slug='moplayer';
