# Play Console answers for mobile number and contacts (v10.121)

What changed: PopPal can save an optional mobile number, and with the contacts permission it shows which contacts
already use PopPal. Fill these in Play Console > App content > Data safety. The privacy policy at `/privacy` on the
friend server already describes both (deploy the Worker first so the live page has the new text).

## Data types

| Data type | Collected | Shared | Processed ephemerally | Required or optional | Purposes |
|---|---|---|---|---|---|
| Personal info > Phone number | Yes | No | No | Optional | App functionality, Account management |
| Personal info > Contacts | Yes | No | Yes | Optional | App functionality |

Notes for the form:
- Phone number: stored on the server only as a keyed hash (HMAC of SHA-256), but Play counts a hashed identifier as
  collected, so answer Yes.
- Contacts: the app sends SHA-256 codes of contact numbers to check who is on PopPal; the server does not store the
  list (it keeps only which PopPal accounts matched, for 30 days). That is "processed ephemerally". Names never leave
  the phone.
- Data is encrypted in transit: Yes (HTTPS).
- Users can request deletion: Yes (the existing `/delete-account` page; it now lists the number and contact matches).

## Permissions declaration

`READ_CONTACTS` is back in the Play build (it was removed in v10.97.20 with the AI powers). It is not a restricted
permission like SMS or call log, so no declaration form is needed. Play's User Data policy asks for a prominent
disclosure before the permission prompt when data leaves the phone: the Friends page shows a dialog that explains what is
sent before Android asks.

## Before release

1. Deploy the friend server with the new code and set the secret `PHONE_PEPPER` (32+ random characters, never change it).
2. Update the Data safety form as above.
3. Later: Firebase phone sign-in (SMS codes) marks numbers as checked; checked numbers then hide unchecked claims.
