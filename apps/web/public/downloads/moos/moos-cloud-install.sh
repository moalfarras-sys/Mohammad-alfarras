#!/usr/bin/env bash
# MoOS installation guidance. This retired conversion entrypoint changes nothing.
set -euo pipefail
cat <<'GUIDE'
MoOS — خيارات التثبيت / Installation options

تثبيت MoOS Cloud على قرص فارغ:
https://moos-site.moalfarras-moos.workers.dev/downloads/moos/installation.html#cloud

Install MoOS Cloud on a blank disk:
https://moos-site.moalfarras-moos.workers.dev/downloads/moos/installation-en#cloud

على جهاز MoOS مثبت: الإعدادات ← التحديثات، أو شغّل moai-do update.
On an existing MoOS computer: System Settings → Updates, or run moai-do update.

لم يتغير أي شيء في جهازك. / Nothing on this computer was changed.
GUIDE
if [[ $# == 1 && ( $1 == --help || $1 == -h ) ]]; then exit 0; fi
exit 78
