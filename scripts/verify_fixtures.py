"""Verify versioned V10 CSV files against the hashes recorded in V10 SQL."""

import hashlib
import re
from pathlib import Path

root = (
    Path(__file__).resolve().parents[1]
    / 'backend/src/main/resources/db'
)

migration = root / 'migration/V10__extended_test_data.sql'
folder = root / 'fixtures/v10'

expected = dict(
    re.findall(
        r'^-- (\w+): \d+ rows; SHA256 ([a-f0-9]{64})$',
        migration.read_text(encoding='utf-8'),
        re.M
    )
)

actual = {
    p.stem: hashlib.sha256(p.read_bytes()).hexdigest()
    for p in folder.glob('*.csv')
}

if not expected or actual != expected:
    raise SystemExit(
        'V10 fixtures do not match the migration manifest. '
        'Do not edit applied fixtures.'
    )

print(f'Verified {len(actual)} immutable V10 fixture files.')