d=__APP_DIR__
[ -d "$d" ] || exit 0
for f in "$d"/*.desktop; do
  [ -f "$f" ] || continue
  echo "@@$f"
  cat "$f"
done
