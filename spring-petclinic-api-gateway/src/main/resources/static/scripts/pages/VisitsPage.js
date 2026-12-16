import { reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { jsonRequest, request, requireArray } from '../api/client.js';
import { clearError, reportError } from '../state/errors.js';
import { today } from '../utils/dates.js';
import { useRequest } from '../utils/useRequest.js';
import { useSubmission } from '../utils/useSubmission.js';

export const VisitsPage = {
    setup() {
        const route = useRoute();
        const router = useRouter();
        const ownerId = route.params.ownerId;
        const petId = route.params.petId;
        const visits = ref([]);
        const vets = ref([]);
        const form = reactive({
            date: today(),
            vetId: '',
            description: ''
        });
        const url = `/api/visit/owners/${ownerId}/pets/${petId}/visits`;
        const state = useRequest(async ({ signal }) => {
            const [visitsData, vetsData] = await Promise.all([
                request(url, { signal }),
                request('/api/vet/vets', { signal })
            ]);
            visits.value = requireArray(visitsData, 'Visits could not be loaded.');
            vets.value = requireArray(vetsData, 'Veterinarians could not be loaded.');
        });
        const submission = useSubmission();

        function vetName(vetId) {
            if (vetId === null || vetId === undefined) {
                return '—';
            }
            const vet = vets.value.find(function (candidate) {
                return candidate.id === vetId;
            });
            return vet ? `${vet.firstName} ${vet.lastName}` : '—';
        }

        async function submit(event) {
            if (!event.target.reportValidity() || !form.vetId || submission.submitting.value) {
                return;
            }

            const errorContext = clearError();
            try {
                await submission.run(async ({ signal }) => {
                    await request(url, {
                        ...jsonRequest('POST', {
                            date: form.date,
                            description: form.description.trim(),
                            vetId: Number(form.vetId)
                        }),
                        signal
                    });
                    await router.push(`/owners/details/${ownerId}`);
                });
            } catch (error) {
                if (!error.cancelled) {
                    reportError(error, errorContext);
                }
            }
        }

        return {
            form,
            visits,
            vets,
            vetName,
            loading: state.loading,
            failed: state.failed,
            failure: state.failure,
            submitting: submission.submitting,
            clearError,
            submit
        };
    },
    template: `
        <section>
            <loading-spinner v-if="loading"></loading-spinner>
            <load-failure v-else-if="failed" :error="failure" resource="Visit data"></load-failure>
            <div v-else>
                <h2>Visits</h2>
                <form @input="clearError" @submit.prevent="submit">
                    <div class="mb-3">
                        <label for="visit-date">Date</label>
                        <input id="visit-date" v-model="form.date" type="date" class="form-control" required>
                    </div>
                    <div class="mb-3">
                        <label for="visit-vet">Veterinarian</label>
                        <select id="visit-vet" v-model="form.vetId" class="form-control" required>
                            <option value="" disabled>Select a veterinarian</option>
                            <option v-for="vet in vets" :key="vet.id" :value="vet.id">
                                {{ vet.firstName }} {{ vet.lastName }}
                            </option>
                        </select>
                    </div>
                    <div class="mb-3">
                        <label for="visit-description">Description</label>
                        <textarea id="visit-description" v-model.trim="form.description" class="form-control" maxlength="8192" style="resize:vertical;" required></textarea>
                    </div>
                    <div>
                        <button class="btn btn-primary" type="submit" :disabled="submitting">
                            {{ submitting ? 'Saving...' : 'Add New Visit' }}
                        </button>
                    </div>
                </form>
                <h3>Previous Visits</h3>
                <table class="table">
                    <thead>
                        <tr>
                            <th class="col-sm-2">Date</th>
                            <th class="col-sm-3">Veterinarian</th>
                            <th>Description</th>
                        </tr>
                    </thead>
                    <tbody>
                        <tr v-for="visit in visits" :key="visit.id">
                            <td class="col-sm-2">{{ visit.date }}</td>
                            <td class="col-sm-3">{{ vetName(visit.vetId) }}</td>
                            <td style="white-space: pre-line">{{ visit.description }}</td>
                        </tr>
                    </tbody>
                </table>
            </div>
        </section>
    `
};
