#!/bin/sh
# =============================================================================
# build.sh
#
# Purpose:
#   Turns the figures of the documentation from TikZ into SVG, beside this
#   folder, where the pages find them. The SVGs are tracked, so only somebody
#   who changes a figure needs LaTeX and Poppler.
#
#   Look at every preview in target/ afterwards: a clean run says nothing
#   about the layout.
#
# Usage:
#   sh build.sh [fig-name.tex ...]      Default: all of them
#
# Exit codes:
#   1  a figure failed
# =============================================================================
cd "$(dirname "$0")" || exit 1
# The labels are 9pt, small beside the text of the pages
SCALE=1.35
mkdir -p target
[ $# -gt 0 ] || set -- fig-*.tex
status=0
for f in "$@"; do
  b=${f%.tex}
  if pdflatex -interaction=nonstopmode -halt-on-error -output-directory=target "$f" >/dev/null &&
     pdftocairo -svg "target/$b.pdf" "../$b.svg" &&
     perl -pi -e "s/(width|height)=\"([0-9.]+)pt\"/sprintf '%s=\"%.1fpt\"', \$1, \$2 * $SCALE/ge if /<svg /" "../$b.svg" &&
     pdftoppm -png -r 150 -singlefile "target/$b.pdf" "target/$b-preview"; then
    echo "ok      $b"
  else
    echo "FAILED  $b" >&2 ; status=1
    grep -A5 '^!' "target/$b.log" >&2
  fi
done
exit $status
