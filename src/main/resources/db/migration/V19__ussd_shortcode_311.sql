-- Switch the live shortcode from the pilot *662*105# to Inkomoko *311#.
UPDATE country_config
SET ussd_service_code = '311',
    updated_at = NOW()
WHERE ussd_service_code IS NULL
   OR ussd_service_code IN ('662*105', '*662*105#', '662105');
