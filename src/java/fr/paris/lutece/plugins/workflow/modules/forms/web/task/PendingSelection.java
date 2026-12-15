/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.web.task;

import java.io.Serializable;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import fr.paris.lutece.plugins.forms.business.FormHome;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;

/**
 * The value an administrator is building on a configuration screen of an edition task, between the requests that choose its form, step, question,
 * code and answer.
 *
 * The configuration components are singletons: kept in one of their fields, the selection was shared by every task and every administrator, and an
 * administrator found in the screen of a task what another had started on another. It is kept in the session of the administrator, for one
 * component and one task, as identifiers only so that the session can be replicated.
 */
final class PendingSelection implements Serializable
{
    private static final long serialVersionUID = 1L;
    private static final String SESSION_PREFIX = "workflow-forms.pendingSelection.";

    private Integer _nIdForm;
    private Integer _nIdStep;
    private Integer _nIdQuestion;
    private String _strCode;
    private String _strResponse;

    /**
     * The selection an administrator is building on the screen of a task, empty when none
     *
     * @param request
     *            the request
     * @param component
     *            the configuration component
     * @param task
     *            the task
     * @return the value being built, the form, step and question read again
     */
    static EditFormResponseConfigValue load( HttpServletRequest request, Object component, ITask task )
    {
        EditFormResponseConfigValue configValue = new EditFormResponseConfigValue( );
        HttpSession session = request.getSession( false );
        Object stored = ( session == null ) ? null : session.getAttribute( key( component, task ) );

        if ( stored instanceof PendingSelection )
        {
            PendingSelection selection = (PendingSelection) stored;
            configValue.setForm( selection._nIdForm == null ? null : FormHome.findByPrimaryKey( selection._nIdForm ) );
            configValue.setStep( selection._nIdStep == null ? null : StepHome.findByPrimaryKey( selection._nIdStep ) );
            configValue.setQuestion( selection._nIdQuestion == null ? null : QuestionHome.findByPrimaryKey( selection._nIdQuestion ) );
            configValue.setCode( selection._strCode );
            configValue.setResponse( selection._strResponse );
        }

        return configValue;
    }

    /**
     * Keeps the selection an administrator is building on the screen of a task
     *
     * @param request
     *            the request
     * @param component
     *            the configuration component
     * @param task
     *            the task
     * @param configValue
     *            the value being built
     */
    static void store( HttpServletRequest request, Object component, ITask task, EditFormResponseConfigValue configValue )
    {
        PendingSelection selection = new PendingSelection( );
        selection._nIdForm = configValue.getForm( ) == null ? null : configValue.getForm( ).getId( );
        selection._nIdStep = configValue.getStep( ) == null ? null : configValue.getStep( ).getId( );
        selection._nIdQuestion = configValue.getQuestion( ) == null ? null : configValue.getQuestion( ).getId( );
        selection._strCode = configValue.getCode( );
        selection._strResponse = configValue.getResponse( );
        request.getSession( true ).setAttribute( key( component, task ), selection );
    }

    private static String key( Object component, ITask task )
    {
        return SESSION_PREFIX + component.getClass( ).getName( ) + "." + task.getId( );
    }
}
