# Sample report files

These two files are deterministic examples for the tiny seeded demonstration dataset inserted by `V2__demo_data.sql` and the corresponding request JSON beside each file. They illustrate the expected headers, type grain, amounts and column order. They are fixture outputs, not the assignment's five-account small profile and not evidence from a 500k-row performance run.

- `booking-wise.csv` — three individual booking rows (flight, hotel, cab) for trip `NW-TRIP-1001`; the request date range excludes the second seeded August flight.
- `trip-wise.xlsx` — one trip row with three bookings aggregated once at trip grain; its request filters by travel date so the July trip is included even though its bookings were created in June.

The local API can reproduce these reports after `docker compose up --build`, using the travel-admin token and same request files.
