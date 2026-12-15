# Release Signing Setup

This project signs Android, Windows, and macOS release artifacts from GitHub Actions. Add secrets in:

`GitHub repo -> Settings -> Secrets and variables -> Actions -> New repository secret`

## macOS Signing And Notarization

Required GitHub secrets:

- `MACOS_CERTIFICATE_BASE64`
- `MACOS_CERTIFICATE_PASSWORD`
- `MACOS_DEVELOPER_IDENTITY`
- `MACOS_KEYCHAIN_PASSWORD`
- `APPLE_ID`
- `APPLE_APP_SPECIFIC_PASSWORD`
- `APPLE_TEAM_ID`

### 1. Create Developer ID Application Certificate

You need a paid Apple Developer Program account.

On your Mac:

1. Open Keychain Access.
2. Choose `Keychain Access -> Certificate Assistant -> Request a Certificate From a Certificate Authority`.
3. Enter your Apple ID email.
4. Choose `Saved to disk`.
5. Save the `.certSigningRequest` file.

In Apple Developer:

1. Open Certificates, Identifiers & Profiles.
2. Click `+`.
3. Choose `Developer ID Application`.
4. Upload the CSR.
5. Download the generated `.cer`.
6. Double-click the `.cer` to install it into Keychain.

To also build a macOS `.pkg` release artifact, repeat the certificate creation flow with `Developer ID Installer`.

Apple docs: https://developer.apple.com/help/account/create-certificates/create-developer-id-certificates/

### 2. Export The Certificate As P12

In Keychain Access:

1. Go to `login -> My Certificates`.
2. Find `Developer ID Application: Your Name (TEAMID)`.
3. Expand it and confirm a private key is underneath it.
4. Right-click the certificate.
5. Choose `Export`.
6. Save as `.p12`.
7. Set a strong export password.

If you created a matching `Developer ID Installer` certificate and want CI to build `.pkg` artifacts, select both certificates and export them together as one `.p12`.

Add that export password as:

```text
MACOS_CERTIFICATE_PASSWORD
```

### 3. Encode The P12

```sh
base64 -i path/to/developer-id-application.p12 -o macos-cert-base64.txt
```

Paste the contents of `macos-cert-base64.txt` into:

```text
MACOS_CERTIFICATE_BASE64
```

### 4. Get The Signing Identity

Run:

```sh
security find-identity -v -p codesigning
```

Use the value that looks like:

```text
Developer ID Application: Your Name (TEAMID)
```

Add it as:

```text
MACOS_DEVELOPER_IDENTITY
```

### 5. Get Apple Team ID

Open your Apple Developer account membership page and copy the Team ID.

Add it as:

```text
APPLE_TEAM_ID
```

Apple account: https://developer.apple.com/account/

### 6. Create An App-Specific Password

Open:

https://appleid.apple.com/

Then:

1. Sign in.
2. Open `Sign-In and Security`.
3. Open `App-Specific Passwords`.
4. Generate a password named `Phoebe GitHub Notarization`.

Add it as:

```text
APPLE_APP_SPECIFIC_PASSWORD
```

### 7. Add Apple ID Email

Add the Apple ID email used for notarization as:

```text
APPLE_ID
```

### 8. Generate A Temporary CI Keychain Password

```sh
openssl rand -base64 32
```

Add the generated value as:

```text
MACOS_KEYCHAIN_PASSWORD
```

## Windows MSI Signing

Windows signing uses Azure Artifact Signing with GitHub OIDC. No PFX file is stored in GitHub.

Required GitHub secrets:

- `AZURE_CLIENT_ID`
- `AZURE_TENANT_ID`
- `AZURE_SIGNING_ENDPOINT`
- `AZURE_SIGNING_ACCOUNT_NAME`
- `AZURE_SIGNING_CERTIFICATE_PROFILE_NAME`

### 1. Create An Azure Artifact Signing Account

Follow the Azure Artifact Signing quickstart:

https://learn.microsoft.com/en-us/azure/artifact-signing/quickstart

Create or note:

- Artifact Signing account name
- Region-specific signing endpoint, for example `https://eus.codesigning.azure.net/`

Add these as:

```text
AZURE_SIGNING_ACCOUNT_NAME
AZURE_SIGNING_ENDPOINT
```

### 2. Complete Identity Validation

Complete the publisher identity validation required by Azure Artifact Signing.

### 3. Create A Certificate Profile

Create a certificate profile in the Artifact Signing account.

Add its name as:

```text
AZURE_SIGNING_CERTIFICATE_PROFILE_NAME
```

### 4. Create A Microsoft Entra App Registration

In Azure Portal:

1. Open Microsoft Entra ID.
2. Open App registrations.
3. Create a new registration for GitHub Actions.
4. Copy the Application/client ID.
5. Copy the Directory/tenant ID.

Add them as:

```text
AZURE_CLIENT_ID
AZURE_TENANT_ID
```

The workflow does not require `AZURE_SUBSCRIPTION_ID`; Azure login is configured with `allow-no-subscriptions: true` because signing only needs the OIDC identity and certificate-profile signer role.

### 5. Add A GitHub Federated Credential

On the app registration:

1. Open `Certificates & secrets`.
2. Open `Federated credentials`.
3. Add a credential for GitHub Actions.
4. Scope it to this repository and the `release` environment.

Use these values:

```text
Organization: j-roskopf
Repository: Phoebe
Entity type: Environment
Environment name: release
Audience: api://AzureADTokenExchange
```

That matches the Windows release job's GitHub environment:

```yaml
environment: release
```

GitHub docs:

https://docs.github.com/en/actions/security-for-github-actions/security-hardening-your-deployments/configuring-openid-connect-in-azure

### 6. Assign Signing Role

Assign the app registration this role scoped to the certificate profile:

```text
Artifact Signing Certificate Profile Signer
```

If `azure/login` reports `No subscriptions found`, keep `allow-no-subscriptions: true` in the workflow, which this repository does.

If it reports that a subscription does not exist, remove any `AZURE_SUBSCRIPTION_ID` secret or make sure the workflow is not passing `subscription-id`. This repository does not pass it.

The signing action still requires the certificate-profile signer role above.

Microsoft docs:

https://learn.microsoft.com/en-us/azure/trusted-signing/tutorial-assign-roles

### 7. Verify In GitHub Actions

Push a release tag that matches `phoebe.versionName` in `gradle.properties`.

The Windows job should:

1. Build `Phoebe-<version>.msi`.
2. Authenticate to Azure using OIDC.
3. Sign the MSI with Azure Artifact Signing.
4. Upload the signed MSI to the draft GitHub Release.

## iOS TestFlight Distribution (Recommended)

The release workflow automatically uploads Release iOS builds to TestFlight using Xcode Cloud Signing when these three App Store Connect API Key secrets are set:

- `APP_STORE_CONNECT_API_KEY_ID`: Key ID from App Store Connect (for example `2X9R4HXF34`)
- `APP_STORE_CONNECT_ISSUER_ID`: Issuer ID UUID from App Store Connect
- `APP_STORE_CONNECT_API_KEY_P8`: The full text of the downloaded `AuthKey_<KEY_ID>.p8` file (base64-encoded also works)

It reuses your existing `APPLE_TEAM_ID` secret (defaulting to `LVCF4PVSY3`). You do **not** need to export `.p12` certificates or download `.mobileprovision` files for TestFlight CI uploads.

### 1. Register App ID And Create App In App Store Connect

1. Open [Apple Developer Identifiers](https://developer.apple.com/account/resources/identifiers/list) and make sure an App ID exists for `com.joetr.phoebe`.
2. Open [App Store Connect](https://appstoreconnect.apple.com/) -> **Apps** -> `+` -> **New App**:
   - Platform: **iOS**
   - Name: **Phoebe**
   - Bundle ID: `com.joetr.phoebe`
   - SKU: `com.joetr.phoebe`

### 2. Create An App Store Connect API Key

1. Open [App Store Connect](https://appstoreconnect.apple.com/) -> **Users and Access** -> **Integrations** -> **App Store Connect API** -> **Team Keys**.
2. Click `+` (Generate API Key).
3. Name it `Phoebe GitHub TestFlight` and choose **Admin** (required for Xcode Cloud Signing to manage distribution certificates and profiles automatically).
4. Download the `.p8` file (Apple only lets you download it once).
5. Copy the **Issuer ID** and **Key ID**, and add all three secrets in GitHub:
   - `APP_STORE_CONNECT_API_KEY_ID`
   - `APP_STORE_CONNECT_ISSUER_ID`
   - `APP_STORE_CONNECT_API_KEY_P8` (paste the full `.p8` contents, including `-----BEGIN PRIVATE KEY-----` and `-----END PRIVATE KEY-----`)

### 3. Local One-Command Upload (Optional)

You can also archive and upload directly from your Mac:

```sh
./scripts/upload-ios-testflight.sh
```

## iOS IPA Signing (Optional)

If you have a paid Apple Developer Plan and want the release CI to automatically generate a signed `.ipa` file that you can drag and drop onto your phone from Finder, add these GitHub secrets:

- `IOS_CERTIFICATE_BASE64`: A base64-encoded `.p12` file containing your iOS Developer or Distribution certificate.
- `IOS_CERTIFICATE_PASSWORD`: The password you set when exporting the `.p12` file.
- `IOS_PROVISIONING_PROFILE_BASE64`: A base64-encoded `.mobileprovision` file containing your provisioning profile with your device UDID.

If these secrets are not set, the workflow will gracefully fall back to packaging an unsigned `.ipa` build.

### 1. Export iOS certificate as P12
1. On your Mac, open **Keychain Access**.
2. Go to **login** (keychain) -> **My Certificates**.
3. Find your active **Apple Development** or **Apple Distribution** certificate.
4. Right-click the certificate and choose **Export**.
5. Save it as `ios-certificate.p12` and set a secure password.
6. Base64-encode this file via Terminal:
   ```sh
   base64 -i ios-certificate.p12 -o ios-cert-base64.txt
   ```
7. Paste the contents of `ios-cert-base64.txt` into the `IOS_CERTIFICATE_BASE64` secret.
8. Add the certificate password as `IOS_CERTIFICATE_PASSWORD`.

### 2. Download iOS Provisioning Profile
1. Open your Apple Developer account profiles:
   https://developer.apple.com/account/resources/profiles/list
2. Click `+` to create a new profile (select **iOS App Development** or **Ad Hoc**).
3. Select your App ID (e.g. `com.phoebe.app`), associate it with your certificate, and select your registered iPhone device.
4. Download the generated `.mobileprovision` file.
5. Base64-encode the file via Terminal:
   ```sh
   base64 -i YourProfile.mobileprovision -o ios-profile-base64.txt
   ```
6. Paste the contents of `ios-profile-base64.txt` into the `IOS_PROVISIONING_PROFILE_BASE64` secret.

