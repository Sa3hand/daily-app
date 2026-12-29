#!/bin/sh
# The Android checks: all, or only the classes named after it: sh check/run.sh ReadingTest BoxTest
cd "$(dirname "$0")/../android" || exit 1; [ -f ../env.sh ] && . ../env.sh; mkdir -p ../tools
for t in "$@"; do set -- "$@" --tests "*$t*"; shift; done
${GRADLE:-./gradlew} --console=plain testDebugUnitTest "$@" > ../tools/build.log 2>&1; code=$?
grep -E "^e: |^w: .*daily|FAILED|Error|Exception|expected|tests completed|BUILD" ../tools/build.log | grep -v "SKIPPED" | head -50
grep -q "^e: " ../tools/build.log && exit 1        # not built: the numbers below would be old ones
python - <<'P'
import glob, xml.etree.ElementTree as E
r = [E.parse(f).getroot() for f in glob.glob('app/build/test-results/testDebugUnitTest/*.xml')]
print(sum(int(x.get('tests')) for x in r), 'checks,', sum(int(x.get('failures')) + int(x.get('errors')) for x in r), 'failed,', sum(int(x.get('skipped')) for x in r), 'skipped;', ', '.join(f"{x.get('name').split('.')[-1]} {float(x.get('time')):.1f}s" for x in r))
P
exit $code
