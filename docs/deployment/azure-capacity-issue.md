# Bringing the server up on Azure: the capacity problem and the fix

Notes on the trouble I hit while getting the server online for Lab 8, and what
actually worked in the end. Keeping it here for the team and the report.

## Short version

The first VM would not restart because of an Azure capacity problem in the
chosen zone. I recreated the VM in the same region but WITHOUT a fixed
availability zone ("No infrastructure redundancy required"), and it started
fine. The server is now online.

## What happened, step by step

1. I created `bonefracture-vm` in **Sweden Central, Availability Zone 3**
   (Standard B2ls_v2, 2 vCPU / 4 GiB). It started the first time and I installed
   Docker on it.
2. I stopped it (deallocated) to save credit.
3. On the next start it failed every time with:

   ```
   ZonalAllocationFailed
   Allocation failed. We do not have sufficient capacity for the requested VM
   size in this zone.
   ```

   Status: **Failed**. The OS disk was intact, only the VM could not be placed.

![Failed VM in the Azure portal](screenshots/azure-zonal-allocation-failed.png)

## Why

When a VM is stopped (deallocated) it releases its physical host. On the next
start Azure has to find a host again in the SAME region and zone. Zone 3 in
Sweden Central was out of capacity, so the restart could not be placed. This is
an Azure-side capacity limit, not a project misconfiguration.

## What I tried before it worked

- Retried Start several times over a few hours: same `ZonalAllocationFailed`.
- Tried to resize to other sizes: at first the size list showed 0 sizes, then
  it loaded but the alternatives had no capacity in the zone either.
- Checked the quota. The portal first looked like 0 vCPUs everywhere, but with
  the "only show items with usage" filter it showed the real numbers for Sweden
  Central: Standard Bsv2 family 2 of 10, total regional 2 of 6. So I DID have
  quota, the problem was purely zonal capacity.

![vCPU quota for Sweden Central](screenshots/azure-quota.png)

- Let the create wizard suggest an alternative. It recommended West Europe, but
  creating there failed with `RequestDisallowedByAzure`: the student
  subscription has a policy that only allows a limited set of regions, and West
  Europe is not one of them.

![Azure policy blocking West Europe](screenshots/azure-region-policy.png)

## What fixed it

I recreated the VM as `bonefracture-vm2` in **Sweden Central** but set
**Availability options = "No infrastructure redundancy required"** (no fixed
zone). Without a pinned zone, Azure places the VM on any free host in the
region, which avoids the zonal capacity problem. It started on the first try.

New server:

- Public IP: **135.116.25.41**
- Size: Standard B2ls_v2 (2 vCPU / 4 GiB), Sweden Central, no zone
- User: `azureuser`

After it was up I added the inbound rule for port 8080, installed Docker,
updated the `DEPLOY_HOST` and `DEPLOY_SSH_KEY` GitHub secrets to the new IP and
key, and ran the Deploy workflow. All steps green, and
`http://135.116.25.41:8080/actuator/health` answers UP from a phone on mobile
data.

## Lesson for next time

- Create student VMs with **no availability zone** ("No infrastructure
  redundancy required") to dodge `ZonalAllocationFailed`.
- The student subscription only allows certain regions; West/North Europe are
  blocked by policy, Sweden Central is allowed.
- Stopping the VM frees the host, so a restart can hit the same capacity
  problem. If it fails to start after a stop, recreate it with no zone rather
  than fighting the restart.

## Fallback (if the server is ever down at demo time)

Run the stack locally with `docker compose up` (tested end to end) and show the
deploy pipeline as work in progress, as the risk plan allows.
