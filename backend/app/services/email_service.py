"""Transactional email sender using Brevo HTTP API."""
import json
import urllib.error
import urllib.request

from app.core.config import settings


def send_otp_email(to_email: str, to_name: str, otp_code: str) -> tuple[bool, str]:
    """Send a 6-digit verification OTP email via Brevo API.

    Returns (sent, message). If Brevo env vars are not configured yet,
    logs the OTP on the server and returns (False, reason) so the caller
    can decide how to handle dev/fallback mode.
    """
    api_key = (settings.brevo_api_key or "").strip()
    sender_email = (settings.brevo_sender_email or "").strip()
    sender_name = (settings.brevo_sender_name or "Baku Picah").strip()

    if not api_key or not sender_email:
        print(f"[EMAIL OTP DEV] To: {to_email} | OTP: {otp_code}")
        return False, "Brevo API key/sender belum dikonfigurasi"

    payload = {
        "sender": {"name": sender_name, "email": sender_email},
        "to": [{"email": to_email, "name": to_name or to_email}],
        "subject": f"Kode Verifikasi Baku Picah: {otp_code}",
        "htmlContent": (
            "<div style='font-family:Arial,sans-serif;max-width:480px;margin:auto;padding:24px;"
            "background:#121212;color:#ffffff;border-radius:12px;border:1px solid #2a2a2a;'>"
            "<h2 style='color:#D92D20;margin-top:0;'>BAKU PICAH</h2>"
            "<p>Halo <strong>" + (to_name or "Petarung") + "</strong>,</p>"
            "<p>Gunakan kode OTP berikut untuk memverifikasi email akunmu:</p>"
            "<div style='font-size:32px;font-weight:bold;letter-spacing:8px;text-align:center;"
            "padding:16px;margin:20px 0;background:#1e1e1e;border-radius:8px;color:#ffffff;'>"
            + otp_code
            + "</div>"
            "<p style='color:#aaaaaa;font-size:13px;'>Kode ini berlaku selama 10 menit. "
            "Jika kamu tidak merasa mendaftar, abaikan email ini.</p>"
            "</div>"
        ),
    }

    req = urllib.request.Request(
        "https://api.brevo.com/v3/smtp/email",
        data=json.dumps(payload).encode("utf-8"),
        headers={
            "accept": "application/json",
            "api-key": api_key,
            "content-type": "application/json",
        },
        method="POST",
    )

    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            if 200 <= resp.status < 300:
                return True, "Kode OTP berhasil dikirim ke email"
            return False, f"Brevo status {resp.status}"
    except urllib.error.HTTPError as exc:
        err_body = exc.read().decode("utf-8", errors="ignore")
        print(f"[BREVO ERROR] {exc.code}: {err_body}")
        return False, f"Gagal mengirim email OTP ({exc.code})"
    except Exception as exc:
        print(f"[BREVO ERROR] {exc}")
        return False, f"Gagal mengirim email OTP: {exc}"
