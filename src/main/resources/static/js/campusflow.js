document.addEventListener('DOMContentLoaded', () => {
    const sidebar = document.getElementById('cfSidebar');
    const sidebarNav = document.getElementById('cfSidebarNav');
    const backdrop = document.getElementById('cfSidebarBackdrop');
    const toggleBtn = document.getElementById('cfSidebarToggle');

    if (sidebarNav) {
        const persistSidebarScroll = () => {
            try {
                sessionStorage.setItem('cfSidebarScrollTop', String(sidebarNav.scrollTop));
            } catch (e) {}
        };
        try {
            const savedScroll = sessionStorage.getItem('cfSidebarScrollTop');
            if (savedScroll !== null) {
                sidebarNav.scrollTop = parseInt(savedScroll, 10) || 0;
            }
        } catch (e) {}

        const activeLink = sidebarNav.querySelector('.cf-nav-link.active');
        if (activeLink) {
            const navRect = sidebarNav.getBoundingClientRect();
            const itemRect = activeLink.getBoundingClientRect();
            if (itemRect.top < navRect.top || itemRect.bottom > navRect.bottom) {
                activeLink.scrollIntoView({ block: 'nearest' });
            }
        }

        sidebarNav.addEventListener('scroll', persistSidebarScroll, { passive: true });
        sidebarNav.querySelectorAll('.cf-nav-link').forEach((link) => {
            link.addEventListener('click', persistSidebarScroll);
        });
    }

    if (toggleBtn && sidebar && backdrop) {
        toggleBtn.addEventListener('click', () => {
            sidebar.classList.toggle('show');
            backdrop.classList.toggle('show');
        });
        backdrop.addEventListener('click', () => {
            sidebar.classList.remove('show');
            backdrop.classList.remove('show');
        });
    }

    // Auto-show and auto-hide Bootstrap toasts
    document.querySelectorAll('.toast').forEach((toastEl) => {
        if (window.bootstrap && bootstrap.Toast) {
            const toast = new bootstrap.Toast(toastEl, { delay: 4500 });
            toast.show();
        }
    });

    // Reusable confirmation dialog for forms with data-confirm
    document.querySelectorAll('form[data-confirm]').forEach((form) => {
        form.addEventListener('submit', (e) => {
            if (form.dataset.confirmed === 'true') {
                return;
            }
            e.preventDefault();
            const msg = form.getAttribute('data-confirm') || 'Are you sure you want to proceed?';
            const modalEl = document.getElementById('cfConfirmModal');
            if (modalEl && window.bootstrap && bootstrap.Modal) {
                document.getElementById('cfConfirmMessage').textContent = msg;
                const confirmBtn = document.getElementById('cfConfirmOkBtn');
                const modal = new bootstrap.Modal(modalEl);
                confirmBtn.onclick = () => {
                    form.dataset.confirmed = 'true';
                    modal.hide();
                    form.submit();
                };
                modal.show();
            } else if (window.confirm(msg)) {
                form.dataset.confirmed = 'true';
                form.submit();
            }
        });
    });

    // Enforce 10-digit Indian mobile number input (digits only, starts with 6-9, max 10 digits)
    document.querySelectorAll('input[data-indian-phone="true"]').forEach((input) => {
        const validatePhoneEl = () => {
            const cleaned = input.value.replace(/\D/g, '').slice(0, 10);
            if (input.value !== cleaned) {
                input.value = cleaned;
            }
            if (cleaned.length > 0 && !/^[6-9]\d{9}$/.test(cleaned)) {
                input.setCustomValidity('Enter a valid 10-digit Indian mobile number starting with 6, 7, 8, or 9.');
            } else {
                input.setCustomValidity('');
            }
        };
        input.addEventListener('input', validatePhoneEl);
        input.addEventListener('blur', validatePhoneEl);
        input.addEventListener('invalid', validatePhoneEl);
        validatePhoneEl();
    });
});

function getCsrfHeaders() {
    const token = document.querySelector('meta[name="_csrf"]')?.getAttribute('content');
    const header = document.querySelector('meta[name="_csrf_header"]')?.getAttribute('content');
    const headers = { 'Content-Type': 'application/json' };
    if (token && header) {
        headers[header] = token;
    }
    return headers;
}

async function markAllNotificationsRead() {
    try {
        const res = await fetch('/api/notifications/read-all', {
            method: 'POST',
            headers: getCsrfHeaders()
        });
        if (res.ok) {
            const badge = document.getElementById('cfNotifBadge');
            if (badge) badge.classList.add('d-none');
            document.querySelectorAll('.cf-notif-unread').forEach(el => el.classList.remove('cf-notif-unread', 'bg-light'));
        }
    } catch (e) {
        console.error('Failed to mark notifications read', e);
    }
}

function resetSelectOptions(selectEl, placeholderText) {
    if (!selectEl) return;
    selectEl.innerHTML = '';
    const opt = document.createElement('option');
    opt.value = '';
    opt.textContent = placeholderText || 'All';
    selectEl.appendChild(opt);
}

async function fetchJsonArray(url) {
    const res = await fetch(url);
    return res.ok ? await res.json() : [];
}

async function populateAcademicSelect(selectId, url, placeholder, mapFn, selectedValue, autoSelectSingle) {
    const sel = document.getElementById(selectId);
    if (!sel) return [];
    resetSelectOptions(sel, placeholder);
    if (!url) return [];
    const list = await fetchJsonArray(url);
    list.forEach(item => {
        const opt = document.createElement('option');
        opt.value = item.id;
        opt.textContent = mapFn(item);
        sel.appendChild(opt);
    });
    if (selectedValue) {
        sel.value = String(selectedValue);
    } else if (autoSelectSingle && list.length === 1) {
        sel.value = String(list[0].id);
    }
    return list;
}

async function onAcademicScopeChange(changedLevel, cfg) {
    const deptVal = cfg.deptId ? (document.getElementById(cfg.deptId)?.value || '') : '';
    const courseVal = cfg.courseId ? (document.getElementById(cfg.courseId)?.value || '') : '';
    const semVal = cfg.semId ? (document.getElementById(cfg.semId)?.value || '') : '';
    const defaultLabel = cfg.defaultLabel || 'All';
    const requireParent = !!cfg.requireParent;

    if (changedLevel === 'DEPARTMENT') {
        if (cfg.courseId) {
            const cUrl = (requireParent && !deptVal) ? null : ('/api/academic/courses' + (deptVal ? ('?departmentId=' + encodeURIComponent(deptVal)) : ''));
            await populateAcademicSelect(cfg.courseId, cUrl, (requireParent && !deptVal) ? '-- Select Department First --' : defaultLabel,
                c => cfg.courseLabel ? cfg.courseLabel(c) : c.code);
        }
        if (cfg.semId) {
            const sUrl = requireParent ? null : ('/api/academic/semesters' + (deptVal ? ('?departmentId=' + encodeURIComponent(deptVal)) : ''));
            await populateAcademicSelect(cfg.semId, sUrl, requireParent ? '-- Select Course First --' : defaultLabel,
                s => `${s.courseCode} • ${s.name}`);
        }
        if (cfg.secId) {
            resetSelectOptions(document.getElementById(cfg.secId), requireParent ? '-- Select Semester First --' : defaultLabel);
        }
        if (cfg.subjId) {
            const subUrl = requireParent ? null : ('/api/academic/subjects' + (deptVal ? ('?departmentId=' + encodeURIComponent(deptVal)) : ''));
            await populateAcademicSelect(cfg.subjId, subUrl, defaultLabel,
                s => `[${s.courseCode} • ${s.semesterName}] ${s.code} - ${s.name}`);
        }
    } else if (changedLevel === 'COURSE') {
        if (cfg.semId) {
            const params = new URLSearchParams();
            if (courseVal) params.set('courseId', courseVal);
            else if (deptVal) params.set('departmentId', deptVal);
            const sUrl = (requireParent && !courseVal) ? null : ('/api/academic/semesters' + (params.toString() ? ('?' + params.toString()) : ''));
            await populateAcademicSelect(cfg.semId, sUrl, (requireParent && !courseVal) ? '-- Select Course First --' : defaultLabel,
                s => courseVal ? s.name : `${s.courseCode} • ${s.name}`);
        }
        if (cfg.secId) {
            resetSelectOptions(document.getElementById(cfg.secId), requireParent ? '-- Select Semester First --' : defaultLabel);
        }
        if (cfg.subjId) {
            const params = new URLSearchParams();
            if (courseVal) params.set('courseId', courseVal);
            else if (deptVal) params.set('departmentId', deptVal);
            const subUrl = (requireParent && !courseVal) ? null : ('/api/academic/subjects' + (params.toString() ? ('?' + params.toString()) : ''));
            await populateAcademicSelect(cfg.subjId, subUrl, defaultLabel,
                s => `[${s.courseCode} • ${s.semesterName}] ${s.code} - ${s.name}`);
        }
    } else if (changedLevel === 'SEMESTER') {
        if (cfg.secId) {
            const secUrl = semVal ? ('/api/academic/sections?semesterId=' + encodeURIComponent(semVal)) : null;
            await populateAcademicSelect(cfg.secId, secUrl, (requireParent && !semVal) ? '-- Select Semester First --' : defaultLabel,
                sec => `Sec ${sec.name}`, null, !!cfg.autoSelectSingleSection);
        }
        if (cfg.subjId) {
            const params = new URLSearchParams();
            if (semVal) params.set('semesterId', semVal);
            else if (courseVal) params.set('courseId', courseVal);
            else if (deptVal) params.set('departmentId', deptVal);
            await populateAcademicSelect(cfg.subjId, '/api/academic/subjects' + (params.toString() ? ('?' + params.toString()) : ''),
                defaultLabel, s => `[${s.courseCode} • ${s.semesterName}] ${s.code} - ${s.name}`);
        }
    }
}

async function filterSubjectsAndSectionsBySemester(semesterId, subjectSelectId, sectionSelectId, allLabel, departmentSelectId) {
    if (subjectSelectId) {
        const subjSel = document.getElementById(subjectSelectId);
        if (subjSel) {
            const params = new URLSearchParams();
            if (semesterId) {
                params.set('semesterId', semesterId);
            } else if (departmentSelectId) {
                const deptVal = document.getElementById(departmentSelectId)?.value;
                if (deptVal) params.set('departmentId', deptVal);
            }
            const url = '/api/academic/subjects' + (params.toString() ? ('?' + params.toString()) : '');
            const subjPlaceholder = subjSel.required ? '-- Select Subject --' : (allLabel || '-- Select Subject --');
            await populateAcademicSelect(subjectSelectId, url, subjPlaceholder,
                s => `[${s.courseCode} • ${s.semesterName}] ${s.code} - ${s.name}`);
        }
    }
    if (sectionSelectId) {
        const secSel = document.getElementById(sectionSelectId);
        if (secSel) {
            if (!semesterId) {
                resetSelectOptions(secSel, secSel.required ? '-- Select Section --' : (allLabel || 'All Sections'));
            } else {
                await populateAcademicSelect(sectionSelectId,
                    '/api/academic/sections?semesterId=' + encodeURIComponent(semesterId),
                    secSel.required ? '-- Select Section --' : (allLabel || 'All Sections'),
                    sec => `Section ${sec.name}`, null, !!secSel.required);
            }
        }
    }
}

async function openStudentEditModal(btn) {
    const d = btn.dataset;
    const setVal = (id, val) => { const el = document.getElementById(id); if (el) el.value = val || ''; };
    setVal('esId', d.id);
    setVal('esFullName', d.fullname);
    setVal('esUsername', d.username);
    setVal('esEmail', d.email);
    setVal('esRegNo', d.regno);
    setVal('esRollNo', d.rollno);
    setVal('esAcademicYear', d.academicyear || '2026-2027');
    setVal('esPhone', d.phone);
    setVal('esGender', d.gender);
    setVal('esDob', d.dob);
    setVal('esAddress', d.address);
    setVal('esCity', d.city);
    setVal('esState', d.state);
    setVal('esGuardianName', d.guardianname);
    setVal('esGuardianPhone', d.guardianphone);
    setVal('esPassword', '');

    setVal('esDept', d.deptid);
    if (d.deptid) {
        await populateAcademicSelect('esCourse', '/api/academic/courses?departmentId=' + encodeURIComponent(d.deptid),
            '-- Select Course --', c => `${c.code} - ${c.name}`, d.courseid);
    }
    if (d.courseid) {
        await populateAcademicSelect('esSem', '/api/academic/semesters?courseId=' + encodeURIComponent(d.courseid),
            '-- Select Semester --', s => s.name, d.semid);
    }
    if (d.semid) {
        await populateAcademicSelect('esSec', '/api/academic/sections?semesterId=' + encodeURIComponent(d.semid),
            '-- Select Section --', sec => `Sec ${sec.name}`, d.secid, true);
    }

    const modalEl = document.getElementById('studentEditModal');
    if (modalEl && window.bootstrap && bootstrap.Modal) {
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    }
}

function openTeacherEditModal(btn) {
    const d = btn.dataset;
    const setVal = (id, val) => { const el = document.getElementById(id); if (el) el.value = val || ''; };
    setVal('etId', d.id);
    setVal('etFullName', d.fullname);
    setVal('etUsername', d.username);
    setVal('etEmail', d.email);
    setVal('etEmpId', d.empid);
    setVal('etDept', d.deptid);
    setVal('etDesig', d.designation);
    setVal('etQual', d.qualification);
    setVal('etSpec', d.specialization);
    setVal('etPhone', d.phone);
    setVal('etHours', d.hours || '18');
    setVal('etGender', d.gender);
    setVal('etJoin', d.joining);
    setVal('etAddress', d.address);
    setVal('etPassword', '');

    const modalEl = document.getElementById('teacherEditModal');
    if (modalEl && window.bootstrap && bootstrap.Modal) {
        bootstrap.Modal.getOrCreateInstance(modalEl).show();
    }
}
