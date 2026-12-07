#!/bin/sh

cd "$(dirname "$0")/../../../target"
java -jar regen-*-shaded.jar invoice --TEST-I_KNOW_WHAT_IM_DOING \
  -R - -D 2026-11-01 -dd 2026-11 -pw 30 \
  -P ../src/test/resources/products.yaml \
  -s ../src/test/resources/seller.yaml \
  -r ../src/test/resources/buyer.yaml \
  -X ../example/tex/to-tex-invoice.xslt \
  -G ../example/tex/generate_pdf.sh \
  -ip 0815 -iq 1.5

java -jar regen-*-shaded.jar cancel --TEST-I_KNOW_WHAT_IM_DOING \
  -R - -D 2026-11-02 \
  -X ../example/tex/to-tex-cancellation.xslt \
  -G ../example/tex/generate_pdf.sh \
  2026-11-01.pdf
