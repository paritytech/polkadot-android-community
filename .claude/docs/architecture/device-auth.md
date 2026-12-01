# Device authentication and confirmation gates

Device authentication asks the person holding the phone for biometrics or the device screen lock (PIN, pattern or password). The app uses it at the controls that confirm a payment at or above the payment threshold, matching iOS. Revealing the recovery phrase keeps its own gate.

Why: an unlocked phone must not be enough to make a large payment.

The gate sits at the confirm control, not at key access. Keys stay readable without device authentication.

## Rules at a glance

1. **`major`** — A control that spends CASH calls `PaymentAuthenticationUseCase.authenticateIfRequired(amount)` before its action runs, and runs the action only on success. Only amounts at or above the payment threshold prompt.
2. **`major`** — Gates use `performOneTimeAuthentication()`, never `performSessionAuthentication()`. A past authentication never counts toward a later gate.
3. **`major`** — Signing, pairing, cross-product proofs and backups do not prompt. Adding a gate to a non-payment control needs a matching iOS decision first.

## Confirmation gates

### Rule

On a tap of a gated control, the app shows the device authentication prompt before the action runs. On success the action runs as before. On a cancel or a failure nothing runs and the screen stays in its pre-tap state. A cancel shows nothing. A failure, such as no screen lock, missing hardware or a prompt error other than a cancel, shows `AuthenticationFailedPresentationError`.

Each gated action prompts on every tap that meets its condition in the table below. A request made while a prompt is live fails at once and runs nothing.

With no screen lock set, the existing helper opens the system enrolment settings. The action runs only if the device is secure afterwards and the prompt then succeeds. Otherwise the gate fails.

### Gated actions

| Action | Gate location |
|--------|---------------|
| Transfer submit at or above the payment threshold, after validation and any privacy confirmation | `SendEnterAmountViewModel.onConfirmClick` |
| Product payment request at or above the payment threshold, Confirm step only | `PaymentRequestViewModel.onApproveClicked` |

Only the Confirm step of a payment request prompts. A request without a Confirm step shows no prompt.

### Payment threshold

A transfer or a product payment request prompts only when its amount is at least half of `CoinageBalance.total` or 50 CASH, whichever is lower. A smaller amount runs without a prompt. If the balance cannot be read, the gate prompts. The rule is `RealPaymentAuthenticationUseCase` in `feature/coinage/impl`.

### Where the gate goes

The confirm handler in the ViewModel calls the gate and wraps its existing body in `BaseViewModel.onAuthenticated`, which runs it on success and shows `AuthenticationFailedPresentationError` on failure. A payment goes through `PaymentAuthenticationUseCase`, called from the screen's interactor (`SendEnterAmountInteractor.authenticateIfRequired`) or, on a screen without an interactor, injected into the ViewModel (`PaymentRequestViewModel`). The recovery phrase reveal (`BackupStatusViewModel.onShowMnemonic`) uses `BackupStatusInteractor.performOneTimeAuthentication` with the same `onAuthenticated` handling.

A cancel arrives as `AuthenticationCancelledException`, a `UserCancellation`, which `showPresentationError` drops. The prompt errors that count as a cancel are `ERROR_USER_CANCELED`, `ERROR_NEGATIVE_BUTTON` and `ERROR_CANCELED` (`biometricPromptError`). Any other prompt error arrives as `AuthenticationFailedException`, which it shows.

### Helper behaviour

The helper is `RealBiometricsService.performOneTimeAuthentication` in `tools/biometrics/impl`.

- A request while a prompt is live fails at once with `AuthenticationCancelledException`.
- `BiometricPromptAuthenticationMethod` never throws. With no activity attached it returns `AuthenticationFailedException`; a tap always has an activity, so a confirm control never hits this. Any other exception from the prompt or the enrolment launch, such as `ActivityNotFoundException` on a device with no enrolment screen, becomes a failure too, so the gate shows it.
- If the system cancels a live prompt, for example when the app leaves the foreground, the prompt reports an error, which maps to a cancel. The screen stays in its pre-tap state.
- A request made after the activity saved its state, for example when validation finishes after the app left the foreground, fails at once as a cancel. `BiometricPrompt` would otherwise drop it without a callback.
