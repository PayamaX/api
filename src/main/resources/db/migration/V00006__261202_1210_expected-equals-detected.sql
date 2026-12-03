alter table "public"."payamak_report"
	add column "is_expected_equals_detected" boolean
		generated always as (expected_diagnostics is not distinct from detected_diagnostics) stored
		not null;
