package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.*

object HandymanLegalAgreementData {
    const val DOCUMENT_TITLE = "HANDYMAN DE PATAZ MASTER CONTRACTOR SERVICE AGREEMENT, LIABILITY WAIVER, AND INDEMNIFICATION DECLARATION"
    const val LAST_REVISED = "Effective November 2026 • Document Version 6.0"

    val FULL_LEGAL_TEXT = """
HANDYMAN DE PATAZ MASTER CONTRACTOR SERVICE AGREEMENT,
COMPREHENSIVE LIABILITY WAIVER, AND INDEMNIFICATION DECLARATION
Company: Handyman De Pataz
Operational Entity: Ryan Wright (Administrative Co-Owner) & Michael (Owner & Lead Field Specialist)
Effective Date: November 2026 • Version 6.0

IMPORTANT NOTICE TO CLIENT:
PLEASE READ THIS ENTIRE LEGAL DOCUMENT CAREFULLY. BY REQUESTING, APPROVING, ACCEPTING, OR PAYING FOR ANY SERVICES, DISPATCHES, ESTIMATES, OR WORK ORDERS PROVIDED BY HANDYMAN DE PATAZ, YOU (THE "CLIENT", "PROPERTY OWNER", OR "AUTHORIZED AGENT") EXPLICITLY AGREE TO BE BOUND BY ALL TERMS, CONDITIONS, LIABILITY WAIVERS, AND INDEMNIFICATION OBLIGATIONS CONTAINED HEREIN.

═══════════════════════════════════════════════════════════════════
SECTION 1: PARTIES AND SCOPE OF LIMITED MAINTENANCE SERVICES
═══════════════════════════════════════════════════════════════════
1.1 Parties: This Agreement is entered into between Handyman De Pataz ("Contractor", "Company", "We", "Us") and the customer, property owner, tenant, property management company, or legal representative authorizing services ("Client", "You").
1.2 Protected Company Parties: For all purposes of this Agreement, "Protected Company Parties" shall include Handyman De Pataz, its co-owners Ryan Wright and Michael, and any future employees, subcontractors, technicians, or legal representatives.
1.3 Scope of Work: Services provided are strictly limited to the tasks detailed in the approved written estimate, digital work order, or dispatch confirmation. Any alterations, unforeseen obstacles, or requests outside the stated scope shall constitute "Extra Work" and shall be billed at standard hourly rates plus materials.

═══════════════════════════════════════════════════════════════════
SECTION 2: PRE-EXISTING CONDITIONS AND LATENT DEFECTS WAIVER
═══════════════════════════════════════════════════════════════════
2.1 Concealed and Pre-Existing Infrastructure: Client expressly acknowledges that residential and commercial structures contain hidden, aged, deteriorated, or non-code-compliant infrastructure concealed within walls, ceilings, beneath flooring, and underground.
2.2 Complete Disclaimer for Latent Conditions: Handyman De Pataz and Protected Company Parties SHALL NOT BE LIABLE FOR, AND CLIENT HEREBY RELEASES THEM FROM, ANY AND ALL CLAIMS ARISING OUT OF:
   a) Corroded, brittle, degraded, galvanized, or polybutylene plumbing pipes that crack, leak, or fail during or following routine fixture connection or shutoff valve operation;
   b) Faulty, ungrounded, non-code-compliant, or overloaded electrical wiring (including knob-and-tube, aluminum wiring, or subpanel deficiencies) discovered during or following electrical work;
   c) Pre-existing dry rot, termite or insect damage, foundation settling, framing deflection, or structural instability;
   d) Pre-existing moisture intrusion, hidden water damage, mold, mildew, or environmental hazards behind drywall, tile, or cabinets.

═══════════════════════════════════════════════════════════════════
SECTION 3: CLIENT-SUPPLIED FIXTURES AND MATERIALS DISCLAIMER
═══════════════════════════════════════════════════════════════════
3.1 No Warranty on Customer-Supplied Materials: When Client supplies or purchases fixtures, faucets, ceiling fans, light fixtures, vanity units, appliances, smart switches, drywall, paint, or hardware:
   a) Handyman De Pataz provides ABSOLUTELY NO WARRANTY OF ANY KIND (express, implied, or statutory) regarding the quality, fitness, safety, or longevity of such materials.
   b) Client assumes 100% of the risk for manufacturing defects, missing internal hardware, factory leaks, or premature electrical failures.
   c) Any additional diagnostic or repair labor required due to defective or incompatible Client-supplied items shall be billed at prevailing hourly labor rates.

═══════════════════════════════════════════════════════════════════
SECTION 4: COMPREHENSIVE LIMITATION OF LIABILITY
═══════════════════════════════════════════════════════════════════
4.1 Absolute Liability Cap: TO THE FULLEST EXTENT PERMITTED BY APPLICABLE LAW, THE TOTAL AGGREGATE LIABILITY OF HANDYMAN DE PATAZ, RYAN WRIGHT, MICHAEL, AND ALL PROTECTED COMPANY PARTIES FOR ANY AND ALL CLAIMS, LOSSES, DAMAGES, OR CONTROVERSIES (WHETHER IN CONTRACT, TORT, NEGLIGENCE, STRICT LIABILITY, OR OTHERWISE) SHALL BE STRICTLY LIMITED TO THE ACTUAL DOLLAR AMOUNT PAID BY CLIENT TO HANDYMAN DE PATAZ FOR THE SPECIFIC SERVICE VISIT GIVING RISE TO THE DISPUTE.
4.2 Consequential and Incidental Damages Bar: IN NO EVENT SHALL CONTRACTOR, RYAN WRIGHT, OR MICHAEL BE LIABLE FOR ANY INDIRECT, SPECIAL, INCIDENTAL, CONSEQUENTIAL, PUNITIVE, OR PROPERTY-DEVALUATION DAMAGES, LOSS OF USE, LOSS OF BUSINESS, LOSS OF RENTAL INCOME, WATER RESTORATION COMPANY FEES, HOTEL OR RELOCATION COSTS, OR ECONOMIC INJURY, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGES.

═══════════════════════════════════════════════════════════════════
SECTION 5: INDEMNIFICATION AND HOLD HARMLESS OBLIGATION
═══════════════════════════════════════════════════════════════════
5.1 Client Indemnity: Client agrees to DEFEND, INDEMNIFY, AND HOLD HARMLESS Handyman De Pataz, Ryan Wright, Michael, and all Protected Company Parties from and against any and all third-party claims, lawsuits, administrative demands, losses, damages, liabilities, fines, penalties, costs, and expenses (including attorney's fees) arising out of or related to:
   a) Client's failure to disclose known structural, plumbing, electrical, or environmental hazards;
   b) Any tenant, guest, co-owner, or neighbor claims regarding work requested or authorized by Client;
   c) Client's failure to obtain required municipal permits, landlord authorizations, or HOA approvals;
   d) Unrestrained pets, domestic animals, or third-party interventions on the premises during work.

═══════════════════════════════════════════════════════════════════
SECTION 6: SHIELDING OF INDIVIDUAL OWNERS AND EMPLOYEES
═══════════════════════════════════════════════════════════════════
6.1 Corporate Veil & Non-Recourse: Client understands and agrees that all estimates, field labor, administrative communications, invoices, and contracts are executed solely on behalf of Handyman De Pataz.
6.2 Personal Shield: Client expressly WAIVES and COVENANTS NOT TO SUE Ryan Wright personally or Michael personally in their individual capacities for any acts, omissions, performance, advice, or disputes arising from company operations.

═══════════════════════════════════════════════════════════════════
SECTION 7: HAZARDOUS MATERIALS AND FIELD WORK SAFETY
═══════════════════════════════════════════════════════════════════
7.1 Safety Rights: The field technician (Michael) reserves the absolute right to halt or decline work immediately, without penalty or liability for unfinished tasks, if hazardous materials (asbestos, lead paint, black toxic mold, pest infestations, biohazards) or dangerous structural conditions are detected.
7.2 Remediation: Client shall be solely responsible for hiring certified abatement specialists prior to the resumption of any work.

═══════════════════════════════════════════════════════════════════
SECTION 8: CLIENT WORKSPACE OBLIGATIONS & PET RESTRAINT
═══════════════════════════════════════════════════════════════════
8.1 Work Area Preparation: Client must provide clear, safe, well-lit access to work zones, electrical circuit breakers, and master water shutoff valves.
8.2 Valuables & Fragile Items: Client must remove all high-value, fragile, or sentimental personal property from work pathways. Company is not responsible for damage to unsecured or fragile items left in work areas.
8.3 Animals: All dogs, cats, and pets must be safely restrained or secured in a separate room for the safety of both the technician and the animals. Company is not responsible for escaped pets.

═══════════════════════════════════════════════════════════════════
SECTION 9: SHIFTTRACK PRO DIGITAL VERIFICATION RECORDS
═══════════════════════════════════════════════════════════════════
9.1 Conclusive Evidence: Handyman De Pataz utilizes ShiftTrack Pro geofence arrival telemetry and timestamped photographic proof. Client agrees that system timestamps, verified geofence coordinates, and verified before/after shift photos constitute prima facie and conclusive proof of technician arrival, billable hours, and verified physical completion.

═══════════════════════════════════════════════════════════════════
SECTION 10: PAYMENT TERMS, LATE CHARGES, AND LIEN RIGHTS
═══════════════════════════════════════════════════════════════════
10.1 Due Upon Completion: Payment is strictly due upon completion of services or issuance of the digital invoice.
10.2 Statutory Mechanics Liens: In accordance with state mechanics' lien laws, failure to pay authorized labor or materials invoices may result in the filing of a legal lien against the real property improved.
10.3 Late Fees and Legal Recovery: Invoices unpaid after 14 days accrue interest at 1.5% per month (or maximum statutory rate). Client agrees to pay all collection costs and reasonable attorney's fees incurred by Company in collecting delinquent balances.

═══════════════════════════════════════════════════════════════════
SECTION 11: DISPUTE RESOLUTION, MANDATORY ARBITRATION & JURY WAIVER
═══════════════════════════════════════════════════════════════════
11.1 Binding Arbitration: Any controversy, claim, or dispute arising out of or relating to this Agreement or services performed shall be resolved exclusively by final, binding arbitration administered by the American Arbitration Association (AAA) in the county of Company's principal place of business.
11.2 JURY AND CLASS ACTION WAIVER: CLIENT AND CONTRACTOR MUTUALLY WAIVE ANY RIGHT TO A TRIAL BY JURY AND AGREE THAT ANY DISPUTE WILL BE CONDUCTED SOLELY ON AN INDIVIDUAL BASIS AND NOT IN A CLASS, CONSOLIDATED, OR REPRESENTATIVE ACTION.
11.3 One-Year Limitation Period: Any claim or legal action arising out of services must be commenced within one (1) year after the date of service, or it shall be permanently barred.

═══════════════════════════════════════════════════════════════════
SECTION 12: SEVERABILITY AND COMPLETE UNDERSTANDING
═══════════════════════════════════════════════════════════════════
12.1 Severability: If any provision of this Agreement is held to be invalid or unenforceable, all remaining provisions shall remain in full force and effect.
12.2 Entire Agreement: This document represents the full and final understanding between Client and Handyman De Pataz regarding liability, legal protections, and service conditions.
    """.trimIndent()
}

@Composable
fun LegalAgreementModal(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(1.5.dp, BloodRed, RoundedCornerShape(20.dp)),
            color = GunmetalDarkest
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(BloodRed)
                                .border(1.5.dp, LavenderPurpleLight, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Gavel,
                                contentDescription = "Legal Protection",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "LEGAL & LIABILITY PROTECTION",
                                color = BloodRedLight,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "Handyman De Pataz Agreement",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("legal_modal_close_btn")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = GunmetalTextLight)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Legal Protection Subtitle Badge
                Surface(
                    color = GunmetalSurface,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, RoyalPurple.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Comprehensive Contractor Terms, Latent Defect Disclaimers, & Full Indemnification",
                            color = GunmetalTextLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Scrollable Legal Agreement Text
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .border(1.dp, GunmetalBorder, RoundedCornerShape(12.dp)),
                    colors = CardDefaults.cardColors(containerColor = GunmetalDark),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp)
                                .verticalScroll(scrollState)
                        ) {
                            Text(
                                text = HandymanLegalAgreementData.FULL_LEGAL_TEXT,
                                color = GunmetalTextLight,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Action Bar (Copy, Share, Dismiss)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = ClipData.newPlainText("Handyman De Pataz Legal Agreement", HandymanLegalAgreementData.FULL_LEGAL_TEXT)
                            clipboard.setPrimaryClip(clip)
                            Toast.makeText(context, "Full Legal Agreement copied to clipboard!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).testTag("copy_legal_text_btn"),
                        border = BorderStroke(1.dp, RoyalPurple),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, tint = LavenderPurpleLight, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Contract", color = LavenderPurpleLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent().apply {
                                action = Intent.ACTION_SEND
                                putExtra(Intent.EXTRA_TITLE, "Handyman De Pataz - Master Contractor Agreement")
                                putExtra(Intent.EXTRA_SUBJECT, "Handyman De Pataz - Master Contractor Agreement & Liability Waiver")
                                putExtra(Intent.EXTRA_TEXT, HandymanLegalAgreementData.FULL_LEGAL_TEXT)
                                type = "text/plain"
                            }
                            val chooserIntent = Intent.createChooser(sendIntent, "Share Legal Agreement")
                            chooserIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(chooserIntent)
                        },
                        modifier = Modifier.weight(1f).testTag("share_legal_text_btn"),
                        border = BorderStroke(1.dp, GunmetalBorder),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share via App", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.9f).testTag("close_legal_dialog_btn"),
                        colors = ButtonDefaults.buttonColors(containerColor = BloodRed),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text("Acknowledge", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
